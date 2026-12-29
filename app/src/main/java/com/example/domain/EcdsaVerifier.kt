package com.example.domain

import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.X509EncodedKeySpec

interface SignatureVerifier {
    fun hasPublicKey(): Boolean
    fun verify(payloadBytes: ByteArray, signatureBytes: ByteArray): Boolean
}

/**
 * Verifies ECDSA P-256 (SHA256withECDSA / DER) signatures using ONLY a public key.
 * Rejects any private key PEM blocks so a signing secret is never accepted by the scanner.
 */
object EcdsaPublicKeyParser {
    fun parseSpkiDerBytes(input: String): ByteArray {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Public key cannot be empty." }
        if (trimmed.contains("PRIVATE KEY", ignoreCase = true)) {
            throw IllegalArgumentException("Private keys are not allowed in the app. Provide a PUBLIC key only.")
        }

        val cleanedB64 = if (trimmed.contains("BEGIN PUBLIC KEY")) {
            trimmed
                .lineSequence()
                .filterNot { it.startsWith("-----") }
                .joinToString("")
                .trim()
        } else {
            trimmed.filterNot { it.isWhitespace() }
        }

        val derBytes = Base64Url.decodeStandard(cleanedB64)
        // Validate immediately as an EC public key
        val key = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(derBytes))
        if (key !is ECPublicKey) {
            throw IllegalArgumentException("Key must be an EC (P-256) public key.")
        }
        return derBytes
    }

    fun normalizeToSpkiBase64(input: String): String {
        val derBytes = parseSpkiDerBytes(input)
        return Base64Url.encodeStandard(derBytes)
    }

    fun toPublicKey(spkiBase64: String): PublicKey {
        val derBytes = parseSpkiDerBytes(spkiBase64)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(derBytes))
    }

    fun fingerprintHex(spkiBase64: String): String {
        val derBytes = parseSpkiDerBytes(spkiBase64)
        val digest = MessageDigest.getInstance("SHA-256").digest(derBytes)
        return digest.take(8).joinToString(":") { byte ->
            val v = byte.toInt() and 0xFF
            v.toString(16).padStart(2, '0').uppercase()
        }
    }
}

class JcaEcdsaVerifier(private val publicKey: PublicKey?) : SignatureVerifier {
    override fun hasPublicKey(): Boolean = publicKey != null

    override fun verify(payloadBytes: ByteArray, signatureBytes: ByteArray): Boolean {
        val key = publicKey ?: return false
        return try {
            val sig = Signature.getInstance("SHA256withECDSA")
            sig.initVerify(key)
            sig.update(payloadBytes)
            sig.verify(signatureBytes)
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun fromSpkiBase64(spkiBase64: String?): JcaEcdsaVerifier {
            if (spkiBase64.isNullOrBlank()) return JcaEcdsaVerifier(null)
            return try {
                JcaEcdsaVerifier(EcdsaPublicKeyParser.toPublicKey(spkiBase64))
            } catch (_: Exception) {
                JcaEcdsaVerifier(null)
            }
        }
    }
}
