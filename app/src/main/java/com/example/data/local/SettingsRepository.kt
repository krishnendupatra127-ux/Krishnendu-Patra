package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.monetization.MonetizationConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "krishnendu_ai_settings")

enum class ReplyTone(
    val id: String,
    val labelEn: String,
    val labelBn: String,
    val promptInstruction: String
) {
    FRIENDLY(
        id = "FRIENDLY",
        labelEn = "Friendly",
        labelBn = "বন্ধুত্বপূর্ণ",
        promptInstruction = "Warm, polite, friendly, and natural like a close friend or helpful acquaintance."
    ),
    PROFESSIONAL(
        id = "PROFESSIONAL",
        labelEn = "Professional",
        labelBn = "পেশাদার",
        promptInstruction = "Courteous, clear, respectful, and professional."
    ),
    CONCISE(
        id = "CONCISE",
        labelEn = "Short & Crisp",
        labelBn = "সংক্ষিপ্ত",
        promptInstruction = "Very brief, direct, and to the point (1 short sentence)."
    ),
    HELPFUL(
        id = "HELPFUL",
        labelEn = "Assistant",
        labelBn = "সহায়ক",
        promptInstruction = "Helpful personal AI assistant representing Krishnendu, offering clear answers or noting that Krishnendu will follow up."
    ),
    WITTY(
        id = "WITTY",
        labelEn = "Light & Fun",
        labelBn = "হালকা মজার",
        promptInstruction = "Upbeat, cheerful, lightly witty, and engaging while remaining respectful."
    );

    fun label(isBengali: Boolean): String = if (isBengali) labelBn else labelEn

    companion object {
        fun fromId(id: String?): ReplyTone = entries.firstOrNull { it.id == id } ?: FRIENDLY
    }
}

enum class ReplyLanguage(
    val id: String,
    val labelEn: String,
    val labelBn: String,
    val promptInstruction: String
) {
    AUTO_MATCH(
        id = "AUTO_MATCH",
        labelEn = "Auto-Match",
        labelBn = "মেসেজ অনুযায়ী",
        promptInstruction = "Reply in the EXACT same language and script as the incoming message (if Bengali script -> reply in Bengali script; if Banglish/Roman Bengali -> reply in natural Banglish or Bengali; if English -> reply in English)."
    ),
    BENGALI(
        id = "BENGALI",
        labelEn = "Bengali (বাংলা)",
        labelBn = "শুধু বাংলা",
        promptInstruction = "Always reply in natural, fluent Bengali (বাংলা script)."
    ),
    ENGLISH(
        id = "ENGLISH",
        labelEn = "English",
        labelBn = "শুধু ইংরেজি",
        promptInstruction = "Always reply in clear, natural English."
    );

    fun label(isBengali: Boolean): String = if (isBengali) labelBn else labelEn

    companion object {
        fun fromId(id: String?): ReplyLanguage = entries.firstOrNull { it.id == id } ?: AUTO_MATCH
    }
}

enum class UiLanguage(val id: String) {
    BENGALI("BENGALI"),
    ENGLISH("ENGLISH");

    companion object {
        fun fromId(id: String?): UiLanguage = entries.firstOrNull { it.id == id } ?: BENGALI
    }
}

enum class SpamBlockMode(
    val id: String,
    val labelEn: String,
    val labelBn: String
) {
    SILENCE(
        id = "SILENCE",
        labelEn = "Silence Only",
        labelBn = "শুধু নীরব রাখুন"
    ),
    REJECT(
        id = "REJECT",
        labelEn = "Block & Reject",
        labelBn = "সরাসরি কাটুন"
    );

    fun label(isBengali: Boolean): String = if (isBengali) labelBn else labelEn

    companion object {
        fun fromId(id: String?): SpamBlockMode = entries.firstOrNull { it.id == id } ?: SILENCE
    }
}

data class AutoReplySettings(
    val masterEnabled: Boolean = true,
    val enabledAppIds: Set<String> = MessagingApp.primaryApps.map { it.id }.toSet(),
    val autoDetectOtherApps: Boolean = false,
    val replyTone: ReplyTone = ReplyTone.FRIENDLY,
    val replyLanguage: ReplyLanguage = ReplyLanguage.AUTO_MATCH,
    val uiLanguage: UiLanguage = UiLanguage.BENGALI,
    val customPersona: String = "",
    val skipGroupChats: Boolean = true,
    val cooldownSeconds: Int = 15,
    val replyDelaySeconds: Int = 2,
    val spamProtectionEnabled: Boolean = true,
    val aiSpamCheckEnabled: Boolean = true,
    val silenceHiddenCalls: Boolean = true,
    val spamBlockMode: SpamBlockMode = SpamBlockMode.SILENCE,
    val spamRiskThreshold: Int = 70,
    val referralCode: String = "",
    val upiId: String = MonetizationConfig.DEFAULT_UPI_ID,
    val websiteUrl: String = ""
)

class SettingsRepository private constructor(private val context: Context) {

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val ENABLED_APP_IDS = stringSetPreferencesKey("enabled_app_ids")
        val AUTO_DETECT_OTHER = booleanPreferencesKey("auto_detect_other_apps")
        val REPLY_TONE = stringPreferencesKey("reply_tone")
        val REPLY_LANGUAGE = stringPreferencesKey("reply_language")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val CUSTOM_PERSONA = stringPreferencesKey("custom_persona")
        val SKIP_GROUP_CHATS = booleanPreferencesKey("skip_group_chats")
        val COOLDOWN_SECONDS = intPreferencesKey("cooldown_seconds")
        val REPLY_DELAY_SECONDS = intPreferencesKey("reply_delay_seconds")
        val SPAM_PROTECTION_ENABLED = booleanPreferencesKey("spam_protection_enabled")
        val AI_SPAM_CHECK_ENABLED = booleanPreferencesKey("ai_spam_check_enabled")
        val SILENCE_HIDDEN_CALLS = booleanPreferencesKey("silence_hidden_calls")
        val SPAM_BLOCK_MODE = stringPreferencesKey("spam_block_mode")
        val SPAM_RISK_THRESHOLD = intPreferencesKey("spam_risk_threshold")
        val REFERRAL_CODE = stringPreferencesKey("referral_code")
        val UPI_ID = stringPreferencesKey("upi_id")
        val WEBSITE_URL = stringPreferencesKey("website_url")
    }

    private val defaultApps = MessagingApp.primaryApps.map { it.id }.toSet()

    val settingsFlow: Flow<AutoReplySettings> = context.dataStore.data.map { prefs ->
        AutoReplySettings(
            masterEnabled = prefs[Keys.MASTER_ENABLED] ?: true,
            enabledAppIds = prefs[Keys.ENABLED_APP_IDS] ?: defaultApps,
            autoDetectOtherApps = prefs[Keys.AUTO_DETECT_OTHER] ?: false,
            replyTone = ReplyTone.fromId(prefs[Keys.REPLY_TONE]),
            replyLanguage = ReplyLanguage.fromId(prefs[Keys.REPLY_LANGUAGE]),
            uiLanguage = UiLanguage.fromId(prefs[Keys.UI_LANGUAGE]),
            customPersona = prefs[Keys.CUSTOM_PERSONA] ?: "",
            skipGroupChats = prefs[Keys.SKIP_GROUP_CHATS] ?: true,
            cooldownSeconds = prefs[Keys.COOLDOWN_SECONDS] ?: 15,
            replyDelaySeconds = prefs[Keys.REPLY_DELAY_SECONDS] ?: 2,
            spamProtectionEnabled = prefs[Keys.SPAM_PROTECTION_ENABLED] ?: true,
            aiSpamCheckEnabled = prefs[Keys.AI_SPAM_CHECK_ENABLED] ?: true,
            silenceHiddenCalls = prefs[Keys.SILENCE_HIDDEN_CALLS] ?: true,
            spamBlockMode = SpamBlockMode.fromId(prefs[Keys.SPAM_BLOCK_MODE]),
            spamRiskThreshold = prefs[Keys.SPAM_RISK_THRESHOLD] ?: 70,
            referralCode = prefs[Keys.REFERRAL_CODE].orEmpty(),
            upiId = prefs[Keys.UPI_ID]?.takeIf { it.isNotBlank() } ?: MonetizationConfig.DEFAULT_UPI_ID,
            websiteUrl = prefs[Keys.WEBSITE_URL].orEmpty()
        )
    }

    suspend fun getSnapshot(): AutoReplySettings = settingsFlow.first()

    suspend fun setMasterEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MASTER_ENABLED] = enabled }
    }

    suspend fun toggleAppEnabled(appId: String, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.ENABLED_APP_IDS] ?: defaultApps).toMutableSet()
            if (enabled) current.add(appId) else current.remove(appId)
            prefs[Keys.ENABLED_APP_IDS] = current
        }
    }

    suspend fun setAutoDetectOtherApps(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DETECT_OTHER] = enabled }
    }

    suspend fun setReplyTone(tone: ReplyTone) {
        context.dataStore.edit { it[Keys.REPLY_TONE] = tone.id }
    }

    suspend fun setReplyLanguage(language: ReplyLanguage) {
        context.dataStore.edit { it[Keys.REPLY_LANGUAGE] = language.id }
    }

    suspend fun setUiLanguage(language: UiLanguage) {
        context.dataStore.edit { it[Keys.UI_LANGUAGE] = language.id }
    }

    suspend fun setCustomPersona(persona: String) {
        context.dataStore.edit { it[Keys.CUSTOM_PERSONA] = persona }
    }

    suspend fun setSkipGroupChats(skip: Boolean) {
        context.dataStore.edit { it[Keys.SKIP_GROUP_CHATS] = skip }
    }

    suspend fun setCooldownSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.COOLDOWN_SECONDS] = seconds.coerceIn(5, 300) }
    }

    suspend fun setReplyDelaySeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.REPLY_DELAY_SECONDS] = seconds.coerceIn(0, 10) }
    }

    suspend fun setSpamProtectionEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SPAM_PROTECTION_ENABLED] = enabled }
    }

    suspend fun setAiSpamCheckEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_SPAM_CHECK_ENABLED] = enabled }
    }

    suspend fun setSilenceHiddenCalls(silence: Boolean) {
        context.dataStore.edit { it[Keys.SILENCE_HIDDEN_CALLS] = silence }
    }

    suspend fun setSpamBlockMode(mode: SpamBlockMode) {
        context.dataStore.edit { it[Keys.SPAM_BLOCK_MODE] = mode.id }
    }

    suspend fun setSpamRiskThreshold(threshold: Int) {
        context.dataStore.edit { it[Keys.SPAM_RISK_THRESHOLD] = threshold.coerceIn(50, 95) }
    }

    suspend fun ensureReferralCode(): String {
        var result = ""
        context.dataStore.edit { prefs ->
            val existing = prefs[Keys.REFERRAL_CODE]
            if (!existing.isNullOrBlank()) {
                result = existing
            } else {
                val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
                val code = buildString {
                    append("KAI-")
                    repeat(6) {
                        append(alphabet.random())
                    }
                }
                prefs[Keys.REFERRAL_CODE] = code
                result = code
            }
        }
        return result
    }

    suspend fun setUpiId(upiId: String) {
        val cleaned = upiId.trim()
        context.dataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs[Keys.UPI_ID] = MonetizationConfig.DEFAULT_UPI_ID
            } else {
                prefs[Keys.UPI_ID] = cleaned
            }
        }
    }

    suspend fun setWebsiteUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WEBSITE_URL] = url.trim()
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: SettingsRepository? = null

        fun getInstance(context: Context): SettingsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: SettingsRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
