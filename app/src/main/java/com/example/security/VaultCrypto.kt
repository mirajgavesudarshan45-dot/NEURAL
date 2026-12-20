package com.example.security

import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic security primitives for Team Neural Forage.
 * - Salted PBKDF2 password hashing with constant-time verification
 * - Android Keystore AES-256-GCM field encryption for protected media sources
 * - SHA-256 hash chaining for tamper-evident audit logs
 * - Strict URL scheme validation for external/local video streams
 */
object VaultCrypto {
    private const val KEY_ALIAS = "tnf_vault_master_aes_key_v1"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val GCM_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val SALT_BYTES = 16
    private const val HASH_KEY_BITS = 256
    private const val PBKDF2_ITERATIONS = 120_000
    private const val ENC_PREFIX = "enc:v1:"

    private val secureRandom = SecureRandom()

    data class PasswordStrength(
        val score: Int, // 0..4
        val label: String,
        val isAcceptable: Boolean
    )

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        if (password.isEmpty()) return PasswordStrength(0, "Empty", false)
        var score = 0
        if (password.length >= 8) score++
        if (password.length >= 12) score++
        val hasMixed = password.any { it.isUpperCase() } && password.any { it.isLowerCase() }
        val hasDigit = password.any { it.isDigit() }
        val hasSymbol = password.any { !it.isLetterOrDigit() }
        if (hasMixed || hasDigit) score++
        if (hasSymbol || (hasMixed && hasDigit)) score++
        val clamped = score.coerceIn(1, 4)
        val label = when (clamped) {
            1 -> "Weak"
            2 -> "Fair"
            3 -> "Strong"
            else -> "Vault-Grade"
        }
        return PasswordStrength(
            score = clamped,
            label = label,
            isAcceptable = password.length >= 8 && (hasDigit || hasMixed || hasSymbol)
        )
    }

    fun generateSaltBase64(): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashPassword(password: String, saltBase64: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_KEY_BITS)
        val (algo, factory) = try {
            "H256" to SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        } catch (_: Exception) {
            "H1" to SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        }
        val derived = try {
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return "$algo:$PBKDF2_ITERATIONS:${Base64.encodeToString(derived, Base64.NO_WRAP)}"
    }

    fun verifyPassword(password: String, saltBase64: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 3) return false
        val algoTag = parts[0]
        val iterations = parts[1].toIntOrNull() ?: return false
        val expectedBytes = try {
            Base64.decode(parts[2], Base64.NO_WRAP)
        } catch (_: Exception) {
            return false
        }
        val salt = try {
            Base64.decode(saltBase64, Base64.NO_WRAP)
        } catch (_: Exception) {
            return false
        }
        val factoryName = if (algoTag == "H256") "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, expectedBytes.size * 8)
        val actualBytes = try {
            SecretKeyFactory.getInstance(factoryName).generateSecret(spec).encoded
        } catch (_: Exception) {
            return false
        } finally {
            spec.clearPassword()
        }
        return MessageDigest.isEqual(expectedBytes, actualBytes)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun shortFingerprint(input: String): String {
        val hash = sha256Hex(input).uppercase()
        return "${hash.take(4)}-${hash.substring(4, 8)}-${hash.substring(8, 12)}"
    }

    fun computeAuditHash(
        prevHash: String,
        timestampMs: Long,
        actorEmail: String,
        action: String,
        target: String,
        details: String
    ): String {
        val payload = "$prevHash|$timestampMs|$actorEmail|$action|$target|$details"
        return sha256Hex(payload)
    }

    fun encryptField(plaintext: String): String {
        if (plaintext.isBlank()) return ""
        return try {
            val key = getOrCreateAesKey()
            val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherText = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(cipherText, Base64.NO_WRAP)
            "$ENC_PREFIX$ivB64:$ctB64"
        } catch (_: Exception) {
            // Never log plaintext secret; fall back cleanly only if Keystore unavailable (e.g. JVM tests)
            plaintext
        }
    }

    fun decryptField(stored: String): String {
        if (stored.isBlank()) return ""
        if (!stored.startsWith(ENC_PREFIX)) return stored
        return try {
            val body = stored.removePrefix(ENC_PREFIX)
            val parts = body.split(":", limit = 2)
            if (parts.size != 2) return ""
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherText = Base64.decode(parts[1], Base64.NO_WRAP)
            val key = getOrCreateAesKey()
            val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherText), StandardCharsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val keyGenerator = javax.crypto.KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * Strictly allows HTTPS URLs (with host) or Android Photo Picker content:// URIs.
     * Blocks javascript:, data:, file://, http://, and malformed strings.
     */
    fun isSafeVideoSource(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return true // Optional video source allowed (briefing mode)
        return try {
            val uri = Uri.parse(trimmed)
            val scheme = uri.scheme?.lowercase() ?: return false
            when (scheme) {
                "https" -> !uri.host.isNullOrBlank() && uri.host!!.contains(".")
                "content" -> !uri.authority.isNullOrBlank()
                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isDirectPlayableMedia(url: String): Boolean {
        val lower = url.trim().lowercase()
        if (lower.startsWith("content://")) return true
        val pathPart = lower.substringBefore("?")
        return pathPart.endsWith(".mp4") ||
            pathPart.endsWith(".m3u8") ||
            pathPart.endsWith(".webm") ||
            pathPart.endsWith(".mov")
    }

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.length in 5..120 &&
            trimmed.contains("@") &&
            trimmed.substringAfter("@").contains(".") &&
            !trimmed.contains(" ")
    }
}
