package com.example.data.security

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricPrompt
import com.example.BuildConfig
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * ابزار رمزنگاری محلی، مشتق‌سازی کلید و هش امن گذرواژه‌ها:
 * - PBKDF2-HMAC-SHA256 با Salt تصادفی ۱۶ بایتی و مقایسه زمان‌ثابت
 * - رمزنگاری AES-256-GCM با AndroidKeyStore (و fallback امن در محیط تست JVM/Robolectric)
 * - امضای HMAC-SHA256 برای لینک و کد دعوت QR
 * - تولید CryptoObject برای احراز هویت بیومتریک قوی
 */
object CryptoAndKeystoreHelper {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val LOCAL_AES_KEY_ALIAS = "parmis_home_local_auth_aes_v1"
    private const val BIOMETRIC_AES_KEY_ALIAS = "parmis_home_biometric_auth_v1"

    private const val PBKDF2_PREFIX = "pbkdf2_v1"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val PBKDF2_KEY_BITS = 256
    private const val SALT_BYTES = 16

    private const val PREFIX_KEYSTORE = "enc_ks_v1:"
    private const val PREFIX_FALLBACK_V1 = "enc_fb_v1:"
    private const val PREFIX_FALLBACK_V2 = "enc_fb_v2:"
    private const val FALLBACK_KEY_PREFS = "parmis_fb_keystore_prefs"
    private const val FALLBACK_KEY_ENTRY = "aes_256_fallback_secret_v2"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12

    private val secureRandom = SecureRandom()

    fun hashPassword(password: String): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = derivePbkdf2(password.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        val saltB64 = encodeB64(salt)
        val hashB64 = encodeB64(derived)
        return "$PBKDF2_PREFIX$$PBKDF2_ITERATIONS$$saltB64$$hashB64"
    }

    fun verifyPasswordHash(password: String, encodedHash: String): Boolean {
        val parts = encodedHash.split('$')
        if (parts.size != 4 || parts[0] != PBKDF2_PREFIX) return false
        val iterations = parts[1].toIntOrNull()?.coerceAtLeast(1) ?: return false
        val salt = decodeB64(parts[2]) ?: return false
        val expected = decodeB64(parts[3]) ?: return false
        val candidate = derivePbkdf2(password.toCharArray(), salt, iterations, expected.size * 8)
        return MessageDigest.isEqual(candidate, expected)
    }

    fun constantTimeEquals(a: String, b: String): Boolean {
        return MessageDigest.isEqual(
            a.toByteArray(StandardCharsets.UTF_8),
            b.toByteArray(StandardCharsets.UTF_8)
        )
    }

    fun encryptSensitiveValue(context: Context, plaintext: String): String {
        val plainBytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        try {
            val key = getOrCreateKeyStoreAesKey(LOCAL_AES_KEY_ALIAS, requireUserAuth = false)
            if (key != null) {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, key)
                val iv = cipher.iv
                val encrypted = cipher.doFinal(plainBytes)
                return "$PREFIX_KEYSTORE${encodeB64(iv)}:${encodeB64(encrypted)}"
            }
        } catch (_: Throwable) {
            // Fallback for environments without AndroidKeyStore hardware provider
        }
        return encryptWithContextFallback(context, plainBytes)
    }

    fun decryptSensitiveValue(context: Context, storedValue: String): String? {
        if (storedValue.isBlank()) return null
        return when {
            storedValue.startsWith(PREFIX_KEYSTORE) -> {
                val payload = storedValue.removePrefix(PREFIX_KEYSTORE)
                val parts = payload.split(':', limit = 2)
                if (parts.size != 2) return null
                val iv = decodeB64(parts[0]) ?: return null
                val cipherBytes = decodeB64(parts[1]) ?: return null
                try {
                    val key = getOrCreateKeyStoreAesKey(LOCAL_AES_KEY_ALIAS, requireUserAuth = false)
                        ?: return null
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
                } catch (_: Throwable) {
                    null
                }
            }
            storedValue.startsWith(PREFIX_FALLBACK_V2) -> {
                val payload = storedValue.removePrefix(PREFIX_FALLBACK_V2)
                val parts = payload.split(':', limit = 2)
                if (parts.size != 2) return null
                val iv = decodeB64(parts[0]) ?: return null
                val cipherBytes = decodeB64(parts[1]) ?: return null
                try {
                    val key = getOrCreateRandomFallbackAesKey(context)
                    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
                    String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
                } catch (_: Throwable) {
                    null
                }
            }
            storedValue.startsWith(PREFIX_FALLBACK_V1) -> null
            else -> storedValue
        }
    }

    fun computeInviteSignature(
        buildingId: String,
        buildingName: String,
        relayToken: String,
        generatedAt: Long,
        expiresAt: Long,
        inviteSecret: String = ""
    ): String {
        val keyMaterial = "${BuildConfig.APPLICATION_ID}|$buildingId|$relayToken|$inviteSecret|invite_hmac_v3"
        val keyBytes = MessageDigest.getInstance("SHA-256").digest(
            keyMaterial.toByteArray(StandardCharsets.UTF_8)
        )
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(keyBytes, "HmacSHA256"))
        val canonicalData = "$buildingId|$buildingName|$relayToken|$generatedAt|$expiresAt"
        val rawSig = mac.doFinal(canonicalData.toByteArray(StandardCharsets.UTF_8))
        return bytesToHex(rawSig)
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val hexChars = "0123456789abcdef"
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = hexChars[v ushr 4]
            out[i * 2 + 1] = hexChars[v and 0x0F]
        }
        return String(out)
    }

    fun verifyInviteSignature(
        buildingId: String,
        buildingName: String,
        relayToken: String,
        generatedAt: Long,
        expiresAt: Long,
        providedSignature: String,
        inviteSecret: String = ""
    ): Boolean {
        if (providedSignature.isBlank()) return false
        val expected = computeInviteSignature(buildingId, buildingName, relayToken, generatedAt, expiresAt, inviteSecret)
        return constantTimeEquals(expected, providedSignature.trim())
    }

    fun createBiometricCryptoObject(): BiometricPrompt.CryptoObject? {
        return try {
            val key = getOrCreateKeyStoreAesKey(BIOMETRIC_AES_KEY_ALIAS, requireUserAuth = true)
                ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            BiometricPrompt.CryptoObject(cipher)
        } catch (_: Throwable) {
            null
        }
    }

    private fun derivePbkdf2(password: CharArray, salt: ByteArray, iterations: Int, keyBits: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, keyBits)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (_: Throwable) {
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
            } catch (_: Throwable) {
                pbkdf2HmacSha256SoftwareFallback(password, salt, iterations, keyBits / 8)
            }
        } finally {
            spec.clearPassword()
        }
    }

    private fun pbkdf2HmacSha256SoftwareFallback(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        keyLenBytes: Int
    ): ByteArray {
        val passBytes = String(password).toByteArray(StandardCharsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passBytes, "HmacSHA256"))
        val blockCount = (keyLenBytes + 31) / 32
        val out = ByteArray(blockCount * 32)
        for (block in 1..blockCount) {
            val blockInput = ByteArray(salt.size + 4)
            System.arraycopy(salt, 0, blockInput, 0, salt.size)
            blockInput[salt.size] = ((block ushr 24) and 0xFF).toByte()
            blockInput[salt.size + 1] = ((block ushr 16) and 0xFF).toByte()
            blockInput[salt.size + 2] = ((block ushr 8) and 0xFF).toByte()
            blockInput[salt.size + 3] = (block and 0xFF).toByte()
            var u = mac.doFinal(blockInput)
            val t = u.copyOf()
            for (iter in 2..iterations) {
                u = mac.doFinal(u)
                for (j in t.indices) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            System.arraycopy(t, 0, out, (block - 1) * 32, 32)
        }
        return out.copyOf(keyLenBytes)
    }

    private fun getOrCreateKeyStoreAesKey(alias: String, requireUserAuth: Boolean): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE)
        keyStore.load(null)
        val existing = keyStore.getKey(alias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val specBuilder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)

        if (requireUserAuth) {
            specBuilder.setUserAuthenticationRequired(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                specBuilder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
            }
        }
        keyGenerator.init(specBuilder.build())
        return keyGenerator.generateKey()
    }

    private fun encryptWithContextFallback(context: Context, plainBytes: ByteArray): String {
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            getOrCreateRandomFallbackAesKey(context),
            GCMParameterSpec(GCM_TAG_BITS, iv)
        )
        val encrypted = cipher.doFinal(plainBytes)
        return "$PREFIX_FALLBACK_V2${encodeB64(iv)}:${encodeB64(encrypted)}"
    }

    @Synchronized
    private fun getOrCreateRandomFallbackAesKey(context: Context): SecretKeySpec {
        val prefs = context.applicationContext.getSharedPreferences(FALLBACK_KEY_PREFS, Context.MODE_PRIVATE)
        val storedB64 = prefs.getString(FALLBACK_KEY_ENTRY, null)
        val existingBytes = storedB64?.let { decodeB64(it) }?.takeIf { it.size == 32 }
        if (existingBytes != null) {
            return SecretKeySpec(existingBytes, "AES")
        }
        val randomKeyBytes = ByteArray(32)
        secureRandom.nextBytes(randomKeyBytes)
        prefs.edit().putString(FALLBACK_KEY_ENTRY, encodeB64(randomKeyBytes)).commit()
        return SecretKeySpec(randomKeyBytes, "AES")
    }

    private fun encodeB64(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decodeB64(value: String): ByteArray? = try {
        Base64.decode(value, Base64.DEFAULT)
    } catch (_: Throwable) {
        null
    }
}
