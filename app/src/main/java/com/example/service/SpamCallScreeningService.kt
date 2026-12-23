package com.example.service

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import android.util.Log
import com.example.ai.AiSpamAnalyzer
import com.example.data.local.AutoReplyRepository
import com.example.data.local.CallLogEntity
import com.example.data.local.CallVerdict
import com.example.data.local.SettingsRepository
import com.example.data.local.SpamBlockMode
import com.example.data.local.SpamRuleEntity
import com.example.data.local.SpamRuleType
import com.example.data.local.UiLanguage
import com.example.ensureBackgroundAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

private const val TAG = "SpamCallScreeningSvc"
private const val ONE_HOUR_MS = 3_600_000L

class SpamCallScreeningService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onScreenCall(callDetails: Call.Details) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            callDetails.callDirection != Call.Details.DIRECTION_INCOMING
        ) {
            allowCall(callDetails)
            return
        }

        val rawNumber = callDetails.handle?.schemeSpecificPart.orEmpty()
        val normalizedNumber = AiSpamAnalyzer.normalizePhoneNumber(rawNumber)
        val callerDisplayName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            callDetails.callerDisplayName.orEmpty().trim()
        } else {
            ""
        }
        val presentation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            callDetails.handlePresentation
        } else {
            TelecomManager.PRESENTATION_ALLOWED
        }
        val isHiddenNumber = normalizedNumber.isBlank() ||
            presentation != TelecomManager.PRESENTATION_ALLOWED

        serviceScope.launch {
            try {
                screenIncomingCall(
                    callDetails = callDetails,
                    displayNumber = rawNumber.ifBlank { "Private / Hidden" },
                    normalizedNumber = normalizedNumber,
                    callerDisplayName = callerDisplayName,
                    isHiddenNumber = isHiddenNumber
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error screening incoming call", e)
                allowCall(callDetails)
            }
        }
    }

    private suspend fun screenIncomingCall(
        callDetails: Call.Details,
        displayNumber: String,
        normalizedNumber: String,
        callerDisplayName: String,
        isHiddenNumber: Boolean
    ) {
        val settings = SettingsRepository.getInstance(applicationContext).getSnapshot()
        if (!settings.spamProtectionEnabled) {
            allowCall(callDetails)
            return
        }

        val repo = AutoReplyRepository.getInstance(applicationContext)
        val isBengali = settings.uiLanguage == UiLanguage.BENGALI
        val rules = repo.getEnabledSpamRulesSnapshot()

        // 1. Allowlist check always takes highest priority
        val allowMatch = findMatchingRule(normalizedNumber, rules, SpamRuleType.ALLOW)
        if (allowMatch != null) {
            allowCall(callDetails)
            repo.insertCallLog(
                CallLogEntity(
                    phoneNumber = displayNumber,
                    callerName = callerDisplayName.ifBlank { allowMatch.label },
                    verdict = CallVerdict.ALLOWED.name,
                    riskScore = 0,
                    category = "Allowlist",
                    reason = if (isBengali) "নিরাপদ তালিকায় রয়েছে" else "Matched your allowlist rule"
                )
            )
            return
        }

        // 2. Blocklist exact / prefix check
        val blockMatch = findMatchingRule(normalizedNumber, rules, SpamRuleType.BLOCK)
        if (blockMatch != null) {
            val verdict = applyBlockAction(callDetails, settings.spamBlockMode)
            repo.insertCallLog(
                CallLogEntity(
                    phoneNumber = displayNumber,
                    callerName = callerDisplayName.ifBlank { blockMatch.label },
                    verdict = verdict.name,
                    riskScore = 98,
                    category = blockMatch.label.ifBlank { "Blocklist" },
                    reason = if (isBengali) {
                        "ব্লক তালিকার নিয়ম (${blockMatch.pattern}) মিলেছে"
                    } else {
                        "Matched your blocklist rule (${blockMatch.pattern})"
                    }
                )
            )
            return
        }

        // 3. Hidden / Private number check
        if (isHiddenNumber && settings.silenceHiddenCalls) {
            val verdict = applyBlockAction(callDetails, settings.spamBlockMode)
            repo.insertCallLog(
                CallLogEntity(
                    phoneNumber = displayNumber,
                    callerName = callerDisplayName,
                    verdict = verdict.name,
                    riskScore = 80,
                    category = "Hidden",
                    reason = if (isBengali) {
                        "প্রাইভেট বা অজানা লুকানো নম্বর আটকানো হয়েছে"
                    } else {
                        "Hidden/private caller number intercepted"
                    }
                )
            )
            return
        }

        // 4. Built-in high-confidence telemarketing prefix heuristic (e.g. India 140 series)
        val digitsOnly = normalizedNumber.filter { it.isDigit() }
        val isKnownTelemarketingPrefix = digitsOnly.startsWith("140") ||
            digitsOnly.startsWith("91140") ||
            digitsOnly.startsWith("0140")
        if (isKnownTelemarketingPrefix) {
            val verdict = applyBlockAction(callDetails, settings.spamBlockMode)
            repo.insertCallLog(
                CallLogEntity(
                    phoneNumber = displayNumber,
                    callerName = callerDisplayName,
                    verdict = verdict.name,
                    riskScore = 90,
                    category = "Telemarketing",
                    reason = if (isBengali) {
                        "140 সিরিজের টেলিমার্কেটিং/প্রমোশনাল নম্বর শনাক্ত হয়েছে"
                    } else {
                        "Known 140-series telemarketing prefix detected"
                    }
                )
            )
            return
        }

        // 5. Fast Gemini AI screening for unknown numbers (time-bounded < 3.2s)
        val recentCount = repo.countRecentCallsFromNumber(
            phoneNumber = displayNumber,
            sinceMillis = System.currentTimeMillis() - ONE_HOUR_MS
        )

        if (settings.aiSpamCheckEnabled) {
            ensureBackgroundAppCheck(applicationContext)
            val analysis = AiSpamAnalyzer.checkIncomingCallFast(
                phoneNumber = normalizedNumber,
                callerDisplayName = callerDisplayName,
                recentCallCountLastHour = recentCount,
                isBengali = isBengali
            )

            if (analysis != null) {
                val shouldBlock = analysis.isSpam && analysis.riskScore >= settings.spamRiskThreshold
                val verdict = if (shouldBlock) {
                    applyBlockAction(callDetails, settings.spamBlockMode)
                } else {
                    allowCall(callDetails)
                    CallVerdict.ALLOWED
                }

                repo.insertCallLog(
                    CallLogEntity(
                        phoneNumber = displayNumber,
                        callerName = callerDisplayName,
                        verdict = verdict.name,
                        riskScore = analysis.riskScore,
                        category = analysis.category,
                        reason = analysis.summary
                    )
                )
                return
            }
        }

        // Fallback: safe allow when AI is disabled or timed out
        allowCall(callDetails)
    }

    private fun findMatchingRule(
        normalizedNumber: String,
        rules: List<SpamRuleEntity>,
        type: SpamRuleType
    ): SpamRuleEntity? {
        if (normalizedNumber.isBlank()) return null
        val targetDigits = normalizedNumber.filter { it.isDigit() }
        return rules.firstOrNull { rule ->
            if (rule.ruleType != type.name) return@firstOrNull false
            val ruleNormalized = AiSpamAnalyzer.normalizePhoneNumber(rule.pattern)
            val ruleDigits = ruleNormalized.filter { it.isDigit() }
            if (ruleDigits.isEmpty()) return@firstOrNull false

            if (rule.isPrefix) {
                normalizedNumber.startsWith(ruleNormalized) || targetDigits.startsWith(ruleDigits)
            } else {
                normalizedNumber == ruleNormalized ||
                    (targetDigits.length >= 10 && targetDigits.endsWith(ruleDigits.takeLast(10)))
            }
        }
    }

    private fun applyBlockAction(
        callDetails: Call.Details,
        mode: SpamBlockMode
    ): CallVerdict {
        val responseBuilder = CallResponse.Builder()
        return if (mode == SpamBlockMode.REJECT) {
            responseBuilder
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(true)
            respondToCall(callDetails, responseBuilder.build())
            CallVerdict.BLOCKED
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                responseBuilder.setSilenceCall(true)
            }
            responseBuilder
                .setDisallowCall(false)
                .setSkipCallLog(false)
                .setSkipNotification(false)
            respondToCall(callDetails, responseBuilder.build())
            CallVerdict.SILENCED
        }
    }

    private fun allowCall(callDetails: Call.Details) {
        respondToCall(callDetails, CallResponse.Builder().build())
    }

    companion object {
        fun isCallScreeningRoleSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

        fun isCallScreeningRoleHeld(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
            val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
            return roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
                roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
        }

        fun createRequestRoleIntent(context: Context): Intent? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
            val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
            return if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
            } else {
                null
            }
        }
    }
}
