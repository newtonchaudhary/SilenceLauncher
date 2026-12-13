package dev.silence.launcher.focus

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object FocusCodeManager {

    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    fun isValidCodeFormat(code: String): Boolean {
        return code.length in setOf(4, 6, 8) && code.all { it.isDigit() }
    }

    fun createSaltedHash(code: String): String {
        require(isValidCodeFormat(code)) { "Focus code must be 4, 6, or 8 digits." }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = derive(code.toCharArray(), salt)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "$ITERATIONS:$saltB64:$hashB64"
    }

    fun verifyCode(code: String, storedRecord: String?): Boolean {
        if (storedRecord.isNullOrBlank() || !isValidCodeFormat(code)) return false
        val parts = storedRecord.split(":")
        if (parts.size != 3) return false

        val iterations = parts[0].toIntOrNull() ?: return false
        if (iterations < 10_000) return false
        val salt = runCatching { Base64.decode(parts[1], Base64.NO_WRAP) }.getOrNull() ?: return false
        val expectedHash = runCatching { Base64.decode(parts[2], Base64.NO_WRAP) }.getOrNull() ?: return false

        val actualHash = runCatching {
            derive(code.toCharArray(), salt, iterations)
        }.getOrNull() ?: return false

        return MessageDigest.isEqual(actualHash, expectedHash)
    }

    private fun derive(chars: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
