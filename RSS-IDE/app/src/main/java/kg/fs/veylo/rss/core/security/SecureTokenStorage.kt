package kg.fs.veylo.rss.core.security

import android.annotation.SuppressLint
import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class StoredOAuthTokens(
    val subject: String,
    val accessToken: String,
    val refreshToken: String? = null,
    val idToken: String? = null,
    val tokenType: String = "Bearer",
    val expiresAtEpochMillis: Long,
    val scope: String? = null
)

@Serializable
data class PendingAuthTransaction(
    val state: String,
    val nonce: String,
    val codeVerifier: String,
    val createdAtEpochMillis: Long,
    val expiresAtEpochMillis: Long
)

interface SecureTokenStorage {
    fun saveTokens(tokens: StoredOAuthTokens)
    fun getTokens(): StoredOAuthTokens?
    fun clearTokens()

    fun savePendingTransaction(transaction: PendingAuthTransaction)
    fun getPendingTransaction(): PendingAuthTransaction?
    fun clearPendingTransaction()
}

class AndroidSecureTokenStorage(
    context: Context,
    private val cipher: KeystoreCipher = KeystoreCipher()
) : SecureTokenStorage {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    override fun saveTokens(tokens: StoredOAuthTokens) {
        val serialized = json.encodeToString(tokens)
        val encrypted = cipher.encrypt(serialized)
        prefs.edit().putString(KEY_TOKENS, encrypted).apply()
    }

    override fun getTokens(): StoredOAuthTokens? {
        val encrypted = prefs.getString(KEY_TOKENS, null) ?: return null
        val decrypted = cipher.decrypt(encrypted) ?: return null
        return runCatching { json.decodeFromString<StoredOAuthTokens>(decrypted) }.getOrNull()
    }

    override fun clearTokens() {
        prefs.edit().remove(KEY_TOKENS).apply()
    }

    @SuppressLint("ApplySharedPref")
    override fun savePendingTransaction(transaction: PendingAuthTransaction) {
        val serialized = json.encodeToString(transaction)
        val encrypted = cipher.encrypt(serialized)
        prefs.edit().putString(KEY_PENDING_TX, encrypted).commit()
    }

    override fun getPendingTransaction(): PendingAuthTransaction? {
        val encrypted = prefs.getString(KEY_PENDING_TX, null) ?: return null
        val decrypted = cipher.decrypt(encrypted) ?: return null
        return runCatching { json.decodeFromString<PendingAuthTransaction>(decrypted) }.getOrNull()
    }

    @SuppressLint("ApplySharedPref")
    override fun clearPendingTransaction() {
        prefs.edit().remove(KEY_PENDING_TX).commit()
    }

    companion object {
        private const val PREFS_NAME = "rss_ide_secure_auth"
        private const val KEY_TOKENS = "enc_oauth_tokens"
        private const val KEY_PENDING_TX = "enc_pending_tx"
    }
}
