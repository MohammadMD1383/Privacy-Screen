package com.example.data

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographically hashes and verifies the optional fallback App PIN using PBKDF2-HMAC-SHA256
 * with a unique 128-bit random salt and constant-time digest verification.
 */
object PinSecurityManager {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val DELIMITER = ":"

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length in 4..8 && pin.all { it in '0'..'9' }
    }

    fun hashPin(pin: String): String {
        require(isValidPinFormat(pin)) { "PIN must be 4 to 8 digits." }
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val derived = deriveKey(pin.toCharArray(), salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        derived.fill(0)
        return "$saltB64$DELIMITER$hashB64"
    }

    fun verifyPin(candidatePin: String, storedHash: String): Boolean {
        if (!isValidPinFormat(candidatePin) || storedHash.isBlank()) return false
        val parts = storedHash.split(DELIMITER)
        if (parts.size != 2) return false
        return try {
            val salt = Base64.decode(parts[0], Base64.NO_WRAP)
            val expectedHash = Base64.decode(parts[1], Base64.NO_WRAP)
            val actualHash = deriveKey(candidatePin.toCharArray(), salt)
            val matches = MessageDigest.isEqual(expectedHash, actualHash)
            actualHash.fill(0)
            expectedHash.fill(0)
            matches
        } catch (_: Exception) {
            false
        }
    }

    private fun deriveKey(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }
}
