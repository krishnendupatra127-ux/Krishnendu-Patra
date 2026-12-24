package com.example.ui

import android.app.Application
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiReplyEngine
import com.example.ai.AiSpamAnalyzer
import com.example.ai.SpamAnalysisResult
import com.example.data.local.AutoReplyRepository
import com.example.data.local.AutoReplyRuleEntity
import com.example.data.local.AutoReplySettings
import com.example.data.local.CallLogEntity
import com.example.data.local.CallVerdict
import com.example.data.local.MessagingApp
import com.example.data.local.ReplyLanguage
import com.example.data.local.ReplyLogEntity
import com.example.data.local.ReplyStatus
import com.example.data.local.ReplyTone
import com.example.data.local.SettingsRepository
import com.example.data.local.SpamBlockMode
import com.example.data.local.SpamRuleEntity
import com.example.data.local.SpamRuleType
import com.example.data.local.UiLanguage
import com.example.monetization.MonetizationConfig
import com.example.monetization.QuotaStatus
import com.example.service.AutoReplyNotificationListenerService
import com.example.service.SpamCallScreeningService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

sealed interface SandboxUiState {
    data object Idle : SandboxUiState
    data object Loading : SandboxUiState
    data class Streaming(val partialReply: String) : SandboxUiState
    data class Success(val reply: String, val latencyMs: Long) : SandboxUiState
    data class Error(val message: String) : SandboxUiState
}

sealed interface SpamScanUiState {
    data object Idle : SpamScanUiState
    data object Loading : SpamScanUiState
    data class Success(val phoneNumber: String, val result: SpamAnalysisResult) : SpamScanUiState
    data class Error(val message: String) : SpamScanUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepo = SettingsRepository.getInstance(application)
    private val autoReplyRepo = AutoReplyRepository.getInstance(application)

    val settings: StateFlow<AutoReplySettings> = settingsRepo.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AutoReplySettings()
        )

    val replyLogs: StateFlow<List<ReplyLogEntity>> = autoReplyRepo.allLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val todayReplyCount: StateFlow<Int> = autoReplyRepo.observeTodayReplyCount()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = 0
        )

    val rules: StateFlow<List<AutoReplyRuleEntity>> = autoReplyRepo.allRules
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val spamRules: StateFlow<List<SpamRuleEntity>> = autoReplyRepo.allSpamRules
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val callLogs: StateFlow<List<CallLogEntity>> = autoReplyRepo.allCallLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val quotaStatus: StateFlow<QuotaStatus> = combine(
        autoReplyRepo.observeTodayAiReplyCount(),
        autoReplyRepo.observeTodayCallScanCount(),
        rules,
        spamRules
    ) { aiRepliesToday, callScansToday, replyRulesList, spamRulesList ->
        QuotaStatus(
            todayAiRepliesUsed = aiRepliesToday,
            todayAiRepliesLimit = MonetizationConfig.FREE_DAILY_AI_REPLIES,
            todaySpamScansUsed = callScansToday,
            todaySpamScansLimit = MonetizationConfig.FREE_DAILY_SPAM_SCANS,
            replyRulesUsed = replyRulesList.size,
            replyRulesLimit = MonetizationConfig.FREE_MAX_REPLY_RULES,
            spamRulesUsed = spamRulesList.size,
            spamRulesLimit = MonetizationConfig.FREE_MAX_SPAM_RULES,
            isProActive = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuotaStatus()
    )

    init {
        viewModelScope.launch {
            settingsRepo.ensureReferralCode()
        }
    }

    private val _isNotificationAccessGranted = MutableStateFlow(
        AutoReplyNotificationListenerService.isNotificationServiceEnabled(application)
    )
    val isNotificationAccessGranted: StateFlow<Boolean> = _isNotificationAccessGranted.asStateFlow()

    val isCallScreeningSupported: Boolean = SpamCallScreeningService.isCallScreeningRoleSupported()

    private val _isCallScreeningRoleHeld = MutableStateFlow(
        SpamCallScreeningService.isCallScreeningRoleHeld(application)
    )
    val isCallScreeningRoleHeld: StateFlow<Boolean> = _isCallScreeningRoleHeld.asStateFlow()

    private val _sandboxState = MutableStateFlow<SandboxUiState>(SandboxUiState.Idle)
    val sandboxState: StateFlow<SandboxUiState> = _sandboxState.asStateFlow()

    private val _spamScanState = MutableStateFlow<SpamScanUiState>(SpamScanUiState.Idle)
    val spamScanState: StateFlow<SpamScanUiState> = _spamScanState.asStateFlow()

    fun refreshPermissions() {
        _isNotificationAccessGranted.value =
            AutoReplyNotificationListenerService.isNotificationServiceEnabled(getApplication())
        _isCallScreeningRoleHeld.value =
            SpamCallScreeningService.isCallScreeningRoleHeld(getApplication())
    }

    fun refreshNotificationAccess() {
        _isNotificationAccessGranted.value =
            AutoReplyNotificationListenerService.isNotificationServiceEnabled(getApplication())
    }

    fun refreshCallScreeningRole() {
        _isCallScreeningRoleHeld.value =
            SpamCallScreeningService.isCallScreeningRoleHeld(getApplication())
    }

    fun createCallScreeningRoleIntent(): Intent? =
        SpamCallScreeningService.createRequestRoleIntent(getApplication())

    fun openNotificationAccessSettings() {
        AutoReplyNotificationListenerService.openNotificationListenerSettings(getApplication())
    }

    fun setMasterEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setMasterEnabled(enabled) }
    }

    fun toggleAppEnabled(app: MessagingApp, enabled: Boolean) {
        viewModelScope.launch { settingsRepo.toggleAppEnabled(app.id, enabled) }
    }

    fun setAutoDetectOtherApps(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAutoDetectOtherApps(enabled) }
    }

    fun setReplyTone(tone: ReplyTone) {
        viewModelScope.launch { settingsRepo.setReplyTone(tone) }
    }

    fun setReplyLanguage(language: ReplyLanguage) {
        viewModelScope.launch { settingsRepo.setReplyLanguage(language) }
    }

    fun toggleUiLanguage() {
        viewModelScope.launch {
            val next = if (settings.value.uiLanguage == UiLanguage.BENGALI) {
                UiLanguage.ENGLISH
            } else {
                UiLanguage.BENGALI
            }
            settingsRepo.setUiLanguage(next)
        }
    }

    fun saveCustomPersona(persona: String) {
        viewModelScope.launch { settingsRepo.setCustomPersona(persona) }
    }

    fun setSkipGroupChats(skip: Boolean) {
        viewModelScope.launch { settingsRepo.setSkipGroupChats(skip) }
    }

    fun setCooldownSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepo.setCooldownSeconds(seconds) }
    }

    fun setReplyDelaySeconds(seconds: Int) {
        viewModelScope.launch { settingsRepo.setReplyDelaySeconds(seconds) }
    }

    // Spam Call Protection settings
    fun setSpamProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setSpamProtectionEnabled(enabled) }
    }

    fun setAiSpamCheckEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAiSpamCheckEnabled(enabled) }
    }

    fun setSilenceHiddenCalls(silence: Boolean) {
        viewModelScope.launch { settingsRepo.setSilenceHiddenCalls(silence) }
    }

    fun setSpamBlockMode(mode: SpamBlockMode) {
        viewModelScope.launch { settingsRepo.setSpamBlockMode(mode) }
    }

    fun setSpamRiskThreshold(threshold: Int) {
        viewModelScope.launch { settingsRepo.setSpamRiskThreshold(threshold) }
    }

    fun saveUpiId(upiId: String) {
        viewModelScope.launch { settingsRepo.setUpiId(upiId) }
    }

    fun saveWebsiteUrl(url: String) {
        viewModelScope.launch { settingsRepo.setWebsiteUrl(url) }
    }

    // Auto-reply rules
    fun addOrUpdateRule(
        keyword: String,
        replyText: String,
        useAiEnhancement: Boolean,
        targetAppId: String,
        existingId: Long = 0L
    ) {
        val cleanKeyword = keyword.trim()
        val cleanReply = replyText.trim()
        if (cleanKeyword.isEmpty() || cleanReply.isEmpty()) return

        viewModelScope.launch {
            val entity = AutoReplyRuleEntity(
                id = existingId,
                keyword = cleanKeyword,
                replyText = cleanReply,
                useAiEnhancement = useAiEnhancement,
                targetAppId = targetAppId,
                isEnabled = true
            )
            if (existingId == 0L) {
                autoReplyRepo.insertRule(entity)
            } else {
                autoReplyRepo.updateRule(entity)
            }
        }
    }

    fun toggleRuleEnabled(rule: AutoReplyRuleEntity, enabled: Boolean) {
        viewModelScope.launch {
            autoReplyRepo.updateRule(rule.copy(isEnabled = enabled))
        }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch {
            autoReplyRepo.deleteRule(id)
        }
    }

    fun deleteLog(id: Long) {
        viewModelScope.launch {
            autoReplyRepo.deleteLog(id)
        }
    }

    fun clearAllLogs() {
        viewModelScope.launch {
            autoReplyRepo.clearAllLogs()
        }
    }

    // Spam rules & call logs
    fun addOrUpdateSpamRule(
        pattern: String,
        isPrefix: Boolean,
        ruleType: SpamRuleType,
        label: String,
        existingId: Long = 0L
    ) {
        val cleanPattern = AiSpamAnalyzer.normalizePhoneNumber(pattern)
        if (cleanPattern.isEmpty()) return

        viewModelScope.launch {
            val entity = SpamRuleEntity(
                id = existingId,
                pattern = cleanPattern,
                isPrefix = isPrefix,
                ruleType = ruleType.name,
                label = label.trim(),
                isEnabled = true
            )
            if (existingId == 0L) {
                autoReplyRepo.insertSpamRule(entity)
            } else {
                autoReplyRepo.updateSpamRule(entity)
            }
        }
    }

    fun toggleSpamRuleEnabled(rule: SpamRuleEntity, enabled: Boolean) {
        viewModelScope.launch {
            autoReplyRepo.updateSpamRule(rule.copy(isEnabled = enabled))
        }
    }

    fun deleteSpamRule(id: Long) {
        viewModelScope.launch {
            autoReplyRepo.deleteSpamRule(id)
        }
    }

    fun deleteCallLog(id: Long) {
        viewModelScope.launch {
            autoReplyRepo.deleteCallLog(id)
        }
    }

    fun clearAllCallLogs() {
        viewModelScope.launch {
            autoReplyRepo.clearAllCallLogs()
        }
    }

    fun analyzeSuspiciousCall(phoneNumber: String, contextDetails: String) {
        val cleanNumber = phoneNumber.trim()
        val cleanDetails = contextDetails.trim()
        if (cleanNumber.isEmpty() && cleanDetails.isEmpty()) return

        val isBengali = settings.value.uiLanguage == UiLanguage.BENGALI
        if (!quotaStatus.value.canScanSpam) {
            _spamScanState.value = SpamScanUiState.Error(
                BilingualProStrings.get(isBengali).quotaReachedScanError
            )
            return
        }

        viewModelScope.launch {
            _spamScanState.value = SpamScanUiState.Loading
            try {
                val result = AiSpamAnalyzer.analyzeNumberOrTranscript(
                    phoneNumber = cleanNumber,
                    contextDetails = cleanDetails,
                    isBengali = isBengali
                )
                _spamScanState.value = SpamScanUiState.Success(
                    phoneNumber = cleanNumber.ifBlank { "Manual Check" },
                    result = result
                )

                autoReplyRepo.insertCallLog(
                    CallLogEntity(
                        phoneNumber = cleanNumber.ifBlank { "Manual Check" },
                        callerName = cleanDetails.take(40),
                        verdict = CallVerdict.CHECKED.name,
                        riskScore = result.riskScore,
                        category = result.category,
                        reason = result.summary
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI spam analysis timed out", e)
                _spamScanState.value = SpamScanUiState.Error(
                    "Analysis timed out. Please check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI spam analysis failed", e)
                _spamScanState.value = SpamScanUiState.Error(
                    e.localizedMessage ?: "Failed to analyze spam risk."
                )
            }
        }
    }

    fun runSandboxReplyTest(
        app: MessagingApp,
        senderName: String,
        incomingMessage: String
    ) {
        val cleanSender = senderName.trim().ifBlank { "Rohan" }
        val cleanMessage = incomingMessage.trim()
        if (cleanMessage.isEmpty()) return

        viewModelScope.launch {
            _sandboxState.value = SandboxUiState.Loading
            val start = System.currentTimeMillis()
            try {
                val currentSettings = settingsRepo.getSnapshot()
                val enabledRules = autoReplyRepo.getEnabledRulesSnapshot()
                val matchedRule = enabledRules.firstOrNull { rule ->
                    (rule.targetAppId == "ALL" || rule.targetAppId == app.id) &&
                        rule.keyword.isNotBlank() &&
                        cleanMessage.contains(rule.keyword.trim(), ignoreCase = true)
                }

                val finalReply: String
                val logStatus: ReplyStatus

                if (matchedRule != null && !matchedRule.useAiEnhancement) {
                    finalReply = matchedRule.replyText
                    logStatus = ReplyStatus.RULE_MATCHED
                } else {
                    val isBengali = currentSettings.uiLanguage == UiLanguage.BENGALI
                    if (!quotaStatus.value.canSendAiReply) {
                        _sandboxState.value = SandboxUiState.Error(
                            BilingualProStrings.get(isBengali).quotaReachedReplyError
                        )
                        return@launch
                    }
                    finalReply = AiReplyEngine.generateReplyStreaming(
                        senderName = cleanSender,
                        incomingMessage = cleanMessage,
                        app = app,
                        settings = currentSettings,
                        ruleHint = matchedRule?.replyText
                    ) { partial ->
                        _sandboxState.value = SandboxUiState.Streaming(partial)
                    }
                    logStatus = ReplyStatus.SIMULATED
                }

                val latency = System.currentTimeMillis() - start
                _sandboxState.value = SandboxUiState.Success(finalReply, latency)

                autoReplyRepo.insertLog(
                    ReplyLogEntity(
                        appId = app.id,
                        appDisplayName = app.displayNameEn,
                        senderName = cleanSender,
                        incomingMessage = cleanMessage,
                        generatedReply = finalReply,
                        status = logStatus.name,
                        latencyMs = latency
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Sandbox AI generation timed out", e)
                _sandboxState.value = SandboxUiState.Error(
                    "Request timed out. Please check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Sandbox AI generation failed", e)
                _sandboxState.value = SandboxUiState.Error(
                    e.localizedMessage ?: "Failed to generate AI reply."
                )
            }
        }
    }
}
