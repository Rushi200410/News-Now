package com.marketpulse.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore

enum class LlmProvider { GEMINI, GROQ }

/** The AppConfig from the spec. Held in a snapshot so UI and service can both observe it. */
data class AppConfig(
    val telegramBotToken: String = "",
    val groupChatId: String = "",
    val adminUserId: String = "",
    val activeProvider: LlmProvider = LlmProvider.GEMINI,
    val geminiApiKey: String = "",
    val groqApiKey: String = "",
    val pollingIntervalSec: Int = 60,
    val similarityThreshold: Double = 0.65,
    val serviceActive: Boolean = false,
    val paused: Boolean = false,
    val lastBackupMillis: Long = 0L,
    val lastUpdateId: Long = 0L
)

/**
 * Secure local preferences (EncryptedSharedPreferences) holding AppConfig.
 * Tokens and API keys are encrypted at rest with an Android Keystore master key.
 */
class ConfigStore private constructor(context: Context) {

    private val prefs: SharedPreferences = openPrefs(context)

    private fun createEncrypted(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    /**
     * If the Keystore key was lost or invalidated (OS restore, lock-screen reset), the stored file
     * can no longer be decrypted and would crash the app on every launch. In that case the file and
     * key are discarded and the user re-enters their settings (or restores a backup).
     */
    private fun openPrefs(context: Context): SharedPreferences =
        try {
            createEncrypted(context).also { it.all } // reading everything forces a decrypt check
        } catch (e: Exception) {
            context.deleteSharedPreferences(FILE_NAME)
            runCatching {
                KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                    .deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
            }
            createEncrypted(context)
        }

    private val _config = MutableStateFlow(read())
    val config: StateFlow<AppConfig> = _config.asStateFlow()

    val current: AppConfig get() = _config.value

    private fun read(): AppConfig = AppConfig(
        telegramBotToken = prefs.getString("bot_token", "") ?: "",
        groupChatId = prefs.getString("chat_id", "") ?: "",
        adminUserId = prefs.getString("admin_id", "") ?: "",
        activeProvider = runCatching {
            LlmProvider.valueOf(prefs.getString("provider", LlmProvider.GEMINI.name)!!)
        }.getOrDefault(LlmProvider.GEMINI),
        geminiApiKey = prefs.getString("gemini_key", "") ?: "",
        groqApiKey = prefs.getString("groq_key", "") ?: "",
        pollingIntervalSec = prefs.getInt("interval", 60),
        similarityThreshold = prefs.getFloat("threshold", 0.65f).toDouble(),
        serviceActive = prefs.getBoolean("service_active", false),
        paused = prefs.getBoolean("paused", false),
        lastBackupMillis = prefs.getLong("last_backup", 0L),
        lastUpdateId = prefs.getLong("last_update_id", 0L)
    )

    /** Replace the whole config and persist it. */
    @Synchronized
    fun save(config: AppConfig) {
        prefs.edit()
            .putString("bot_token", config.telegramBotToken.trim())
            .putString("chat_id", config.groupChatId.trim())
            .putString("admin_id", config.adminUserId.trim())
            .putString("provider", config.activeProvider.name)
            .putString("gemini_key", config.geminiApiKey.trim())
            .putString("groq_key", config.groqApiKey.trim())
            .putInt("interval", config.pollingIntervalSec.coerceIn(30, 300))
            .putFloat("threshold", config.similarityThreshold.toFloat())
            .putBoolean("service_active", config.serviceActive)
            .putBoolean("paused", config.paused)
            .putLong("last_backup", config.lastBackupMillis)
            .putLong("last_update_id", config.lastUpdateId)
            .apply()
        _config.value = read()
    }

    /** Atomic read-modify-write, safe to call from the service and the UI. */
    @Synchronized
    fun update(transform: (AppConfig) -> AppConfig) {
        save(transform(_config.value))
    }

    companion object {
        private const val FILE_NAME = "marketpulse_secure_prefs"

        @Volatile
        private var instance: ConfigStore? = null

        fun get(context: Context): ConfigStore =
            instance ?: synchronized(this) {
                instance ?: ConfigStore(context.applicationContext).also { instance = it }
            }
    }
}
