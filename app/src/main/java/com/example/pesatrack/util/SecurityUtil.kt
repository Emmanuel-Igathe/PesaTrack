package com.example.pesatrack.util

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object SecurityUtil {

    private const val PBKDF2_ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val PREFIX = "pbkdf2"

    data class ValidationResult(
        val isValid: Boolean,
        val errorMessage: String? = null,
        val hasMinLength: Boolean = false,
        val hasUppercase: Boolean = false,
        val hasDigit: Boolean = false,
        val hasSpecialChar: Boolean = false
    )

    fun validatePassword(password: String): ValidationResult {
        val hasMinLength = password.length >= 8
        val hasUppercase = password.any { it.isUpperCase() }
        val hasDigit = password.any { it.isDigit() }
        val specialCharacters = "!@#$%^&*()_+-=[]{};':\"|,.<>/?`~"
        val hasSpecialChar = password.any { specialCharacters.contains(it) }

        val isValid = hasMinLength && hasUppercase && hasDigit && hasSpecialChar

        val message = when {
            !hasMinLength -> "Password must be at least 8 characters"
            !hasUppercase -> "Password must include at least one capital letter (A-Z)"
            !hasDigit -> "Password must include at least one number (0-9)"
            !hasSpecialChar -> "Password must include at least one special character (!@#$%^&*...)"
            else -> null
        }

        return ValidationResult(
            isValid = isValid,
            errorMessage = message,
            hasMinLength = hasMinLength,
            hasUppercase = hasUppercase,
            hasDigit = hasDigit,
            hasSpecialChar = hasSpecialChar
        )
    }

    /**
     * Hashes a password with a random salt using PBKDF2-HMAC-SHA256.
     * Stored format: pbkdf2$<iterations>$<saltBase64>$<hashBase64>
     * This is deliberately slow (~100ms): call it off the main thread.
     */
    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password, salt, PBKDF2_ITERATIONS)
        return "$PREFIX\$$PBKDF2_ITERATIONS\$${b64(salt)}\$${b64(hash)}"
    }

    fun verifyPassword(password: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return false

        if (isLegacyHash(storedHash)) {
            // Old unsalted SHA-256 hash from before the security update
            val legacy = MessageDigest.getInstance("SHA-256")
                .digest(password.toByteArray())
                .joinToString("") { "%02x".format(it) }
            return MessageDigest.isEqual(
                legacy.toByteArray(),
                storedHash.lowercase().toByteArray()
            )
        }

        val parts = storedHash.split("$")
        if (parts.size != 4) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        return try {
            val salt = Base64.decode(parts[2], Base64.NO_WRAP)
            val expected = Base64.decode(parts[3], Base64.NO_WRAP)
            MessageDigest.isEqual(pbkdf2(password, salt, iterations), expected)
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    /** True if the stored hash is the old SHA-256 format and should be upgraded. */
    fun isLegacyHash(storedHash: String): Boolean =
        storedHash.isNotBlank() && !storedHash.startsWith("$PREFIX$")

    private fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
}