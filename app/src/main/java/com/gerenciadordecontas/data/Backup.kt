package com.gerenciadordecontas.data

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BackupAccount(
    val name: String,
    val password: String? = null,
    val notes: String = "",
    val color: Int = 0,
    val readyAt: Long? = null,
    /** Fruit id to quantity. */
    val fruits: Map<String, Int> = emptyMap(),
)

/**
 * Turns the accounts into a file that only opens with the password chosen by the user.
 *
 * The passwords in the database are tied to this phone, so the backup is the only way to take the accounts to
 * another one. It is encrypted with AES-GCM and a key derived from the password with PBKDF2.
 */
object BackupFile {

    class NotABackup : Exception()

    class WrongPassword : Exception()

    @Serializable
    private data class Envelope(
        val app: String,
        val version: Int,
        val iterations: Int,
        val salt: String,
        val iv: String,
        val data: String,
    )

    @Serializable
    private data class Content(val accounts: List<BackupAccount>)

    private const val APP = "gerenciador-de-contas"
    private const val VERSION = 1
    private const val ITERATIONS = 600_000
    private const val MAX_ITERATIONS = 5_000_000
    private const val TAG_BITS = 128

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val base64 = Base64.getEncoder()

    fun write(accounts: List<BackupAccount>, password: String): ByteArray {
        val salt = randomBytes(16)
        val iv = randomBytes(12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS), GCMParameterSpec(TAG_BITS, iv))
        }
        val data = cipher.doFinal(json.encodeToString(Content(accounts)).toByteArray())
        val envelope = Envelope(
            app = APP,
            version = VERSION,
            iterations = ITERATIONS,
            salt = base64.encodeToString(salt),
            iv = base64.encodeToString(iv),
            data = base64.encodeToString(data),
        )
        return json.encodeToString(envelope).toByteArray()
    }

    /** @throws NotABackup if the file was not made by this app. @throws WrongPassword if it does not open. */
    fun read(file: ByteArray, password: String): List<BackupAccount> {
        try {
            val envelope = json.decodeFromString<Envelope>(String(file))
            if (envelope.app != APP || envelope.version > VERSION || envelope.iterations !in 1..MAX_ITERATIONS) {
                throw NotABackup()
            }
            val decoder = Base64.getDecoder()
            val key = key(password, decoder.decode(envelope.salt), envelope.iterations)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, decoder.decode(envelope.iv)))
            }
            return json.decodeFromString<Content>(String(cipher.doFinal(decoder.decode(envelope.data)))).accounts
        } catch (_: SerializationException) {
            throw NotABackup()
        } catch (_: IllegalArgumentException) {
            throw NotABackup()
        } catch (_: GeneralSecurityException) {
            throw WrongPassword()
        }
    }

    private fun key(password: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    }

    private fun randomBytes(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes)
}
