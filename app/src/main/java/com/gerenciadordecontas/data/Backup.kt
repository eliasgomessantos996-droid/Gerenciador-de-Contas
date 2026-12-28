package com.gerenciadordecontas.data

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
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
    val rolls: List<BackupRoll> = emptyList(),
)

@Serializable
data class BackupRoll(val at: Long, val fruit: String? = null, val kept: Boolean = true)

@Serializable
data class BackupMark(
    val fruit: String,
    val value: Long? = null,
    val permanentValue: Long? = null,
    val valuedAt: Long? = null,
    val wished: Boolean = false,
)

/** What a backup holds. New fields need a default value, so that the files of older versions still open. */
@Serializable
data class Backup(val accounts: List<BackupAccount>, val marks: List<BackupMark> = emptyList())

/**
 * Turns a [Backup] into a file that only opens with the password chosen by the user.
 *
 * The passwords in the database are tied to this phone, so the backup is the only way to take the accounts to
 * another one. It is encrypted with AES-GCM and a key derived from the password with PBKDF2, with the number of
 * iterations that OWASP recommends for each hash.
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

    private const val APP = "gerenciador-de-contas"
    private const val VERSION = 2
    private const val ITERATIONS = 220_000
    private const val MAX_ITERATIONS = 5_000_000
    private const val TAG_BITS = 128

    /** By version of the file. The first one needed 600,000 iterations, which take three times as long on Android. */
    private val keyAlgorithms = mapOf(1 to "PBKDF2WithHmacSHA256", 2 to "PBKDF2WithHmacSHA512")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val base64 = Base64.getEncoder()

    fun write(backup: Backup, password: String): ByteArray {
        val salt = randomBytes(16)
        val iv = randomBytes(12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key(password, salt, ITERATIONS, VERSION), GCMParameterSpec(TAG_BITS, iv))
        }
        val data = cipher.doFinal(json.encodeToString(backup).toByteArray())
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
    fun read(file: ByteArray, password: String): Backup {
        try {
            val envelope = json.decodeFromString<Envelope>(String(file))
            if (envelope.app != APP || envelope.version !in keyAlgorithms || envelope.iterations !in 1..MAX_ITERATIONS) {
                throw NotABackup()
            }
            val decoder = Base64.getDecoder()
            val key = key(password, decoder.decode(envelope.salt), envelope.iterations, envelope.version)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, decoder.decode(envelope.iv)))
            }
            return json.decodeFromString<Backup>(String(cipher.doFinal(decoder.decode(envelope.data))))
        } catch (_: SerializationException) {
            throw NotABackup()
        } catch (_: IllegalArgumentException) {
            throw NotABackup()
        } catch (_: GeneralSecurityException) {
            throw WrongPassword()
        }
    }

    private fun key(password: String, salt: ByteArray, iterations: Int, version: Int): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return SecretKeySpec(SecretKeyFactory.getInstance(keyAlgorithms.getValue(version)).generateSecret(spec).encoded, "AES")
    }

    private fun randomBytes(size: Int) = ByteArray(size).also(SecureRandom()::nextBytes)
}
