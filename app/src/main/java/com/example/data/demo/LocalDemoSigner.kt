package com.example.data.demo

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.example.domain.Base64Url
import com.example.domain.EcdsaPublicKeyParser
import com.example.domain.FareCalculator
import com.example.domain.IssuedTicket
import com.example.domain.StationDirectory
import com.example.domain.TicketPayload
import com.example.domain.TicketValidator
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.UUID

/**
 * Built-in local demo simulator used ONLY when no external Python Flask mock server
 * is running (e.g., standalone emulator preview).
 *
 * Security note:
 * - No private key is hardcoded in source code, assets, or resources.
 * - On Android devices, an ECDSA P-256 keypair is generated inside Android Keystore
 *   so the private key remains non-exportable inside the OS keystore.
 * - The Scanner always verifies tickets using ONLY the exported X.509 SPKI public key
 *   through the exact same TicketValidator pipeline used for Flask-signed tickets.
 * - For real client/server separation, switch to Flask Server mode in Settings.
 */
class LocalDemoSigner {
    private val keyAlias = "py_qr_ticket_local_demo_ec_p256"
    private var memoryFallbackPair: KeyPair? = null

    data class PublicKeyInfo(
        val spkiBase64: String,
        val fingerprint: String,
    )

    @Synchronized
    private fun getOrCreateKeyMaterial(): Pair<PrivateKey, PublicKey> {
        // Attempt Android Keystore first (non-exportable private key)
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) {
                val privateKey = keyStore.getKey(keyAlias, null) as? PrivateKey
                val publicKey = keyStore.getCertificate(keyAlias)?.publicKey
                if (privateKey != null && publicKey != null) {
                    return privateKey to publicKey
                }
            }
            val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
            )
                .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                .setDigests(KeyProperties.DIGEST_SHA256)
                .build()
            generator.initialize(spec)
            val kp = generator.generateKeyPair()
            return kp.private to kp.public
        } catch (_: Exception) {
            // Fallback for non-Android JVM / Robolectric test environments
            val existing = memoryFallbackPair
            if (existing != null) return existing.private to existing.public
            val kp = generateMemoryKeyPair()
            memoryFallbackPair = kp
            return kp.private to kp.public
        }
    }

    @Synchronized
    fun rotateKey(): PublicKeyInfo {
        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(keyAlias)) {
                keyStore.deleteEntry(keyAlias)
            }
        } catch (_: Exception) {
            // Ignore outside Android Keystore
        }
        memoryFallbackPair = null
        return publicKeyInfo()
    }

    fun publicKeyInfo(): PublicKeyInfo {
        val (_, publicKey) = getOrCreateKeyMaterial()
        val spkiB64 = Base64Url.encodeStandard(publicKey.encoded)
        val fingerprint = EcdsaPublicKeyParser.fingerprintHex(spkiB64)
        return PublicKeyInfo(spkiBase64 = spkiB64, fingerprint = fingerprint)
    }

    fun issueDemoTicket(
        directory: StationDirectory,
        originCode: String,
        destinationCode: String,
        submittedFareSen: Int,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
    ): Result<IssuedTicket> {
        val origin = originCode.trim().uppercase()
        val destination = destinationCode.trim().uppercase()
        if (!directory.contains(origin)) {
            return Result.failure(IllegalArgumentException("Unknown origin station code: $origin"))
        }
        if (!directory.contains(destination)) {
            return Result.failure(IllegalArgumentException("Unknown destination station code: $destination"))
        }
        if (origin == destination) {
            return Result.failure(IllegalArgumentException("Origin and destination cannot be the same station."))
        }
        val quote = FareCalculator.quote(directory, origin, destination)
            ?: return Result.failure(IllegalArgumentException("Invalid route selected."))
        if (submittedFareSen != quote.fareSen) {
            return Result.failure(
                IllegalArgumentException(
                    "Fare mismatch: got $submittedFareSen sen, expected ${quote.fareSen} sen."
                )
            )
        }

        val ticketId = "PYD-${UUID.randomUUID().toString().replace("-", "").take(10).uppercase()}"
        val payload = TicketPayload(
            ticketId = ticketId,
            origin = origin,
            destination = destination,
            fareSen = quote.fareSen,
            issuedAt = nowEpochSeconds,
            expiresAt = nowEpochSeconds + TICKET_TTL_SECONDS,
        )

        val canonicalBytes = payload.toCanonicalJson().toByteArray(Charsets.UTF_8)
        val (privateKey, _) = getOrCreateKeyMaterial()
        val signatureBytes = Signature.getInstance("SHA256withECDSA").run {
            initSign(privateKey)
            update(canonicalBytes)
            sign()
        }

        val payloadB64 = Base64Url.encodeUrlNoPadding(canonicalBytes)
        val sigB64 = Base64Url.encodeUrlNoPadding(signatureBytes)
        val qrContent = "${TicketValidator.ENVELOPE_PREFIX}.$payloadB64.$sigB64"

        return Result.success(
            IssuedTicket(
                payload = payload,
                qrContent = qrContent,
                algorithm = "SHA256withECDSA",
                curve = "P-256 (Local Demo)",
                stops = quote.stopsTravelled,
            )
        )
    }

    private fun generateMemoryKeyPair(): KeyPair {
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec("secp256r1"))
        return gen.generateKeyPair()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TICKET_TTL_SECONDS = 7200L
    }
}
