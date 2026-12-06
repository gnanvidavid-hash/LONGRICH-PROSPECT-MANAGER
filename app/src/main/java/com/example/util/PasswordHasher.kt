package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
object PasswordHasher {
  private const val ITERATIONS = 12_000
  private const val KEY_LENGTH_BITS = 256
  // SHA-256 digest of the designated admin access code
  private const val ADMIN_CODE_SHA256_HEX =
    "e32e2c6538a2ff2e6ab77c9263ab9cbf91673abeec4f5d02b7c44eff1a3de31e"
  private val secureRandom = SecureRandom()

  fun generateSalt(): String {
    val bytes = ByteArray(16)
    secureRandom.nextBytes(bytes)
    return Base64.encode(bytes)
  }

  fun hashPassword(password: String, saltBase64: String): String {
    val salt = Base64.decode(saltBase64)
    val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    val hash = factory.generateSecret(spec).encoded
    return Base64.encode(hash)
  }

  fun verifyPassword(password: String, saltBase64: String, expectedHashBase64: String): Boolean {
    if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
    val candidate = Base64.decode(hashPassword(password, saltBase64))
    val expected = Base64.decode(expectedHashBase64)
    return MessageDigest.isEqual(candidate, expected)
  }

  fun verifyAdminAccessCode(code: String): Boolean {
    val trimmed = code.trim()
    if (trimmed.isEmpty()) return false
    val digest = MessageDigest.getInstance("SHA-256").digest(trimmed.toByteArray(Charsets.UTF_8))
    val expected = hexToBytes(ADMIN_CODE_SHA256_HEX)
    return MessageDigest.isEqual(digest, expected)
  }

  private fun hexToBytes(hex: String): ByteArray {
    val len = hex.length
    val out = ByteArray(len / 2)
    for (i in 0 until len step 2) {
      out[i / 2] = hex.substring(i, i + 2).toInt(16).toByte()
    }
    return out
  }
}
