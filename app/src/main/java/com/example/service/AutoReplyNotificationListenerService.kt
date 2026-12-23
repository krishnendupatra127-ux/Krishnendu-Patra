package com.example.service

import android.app.Notification
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.ai.AiReplyEngine
import com.example.data.local.AutoReplyRepository
import com.example.data.local.MessagingApp
import com.example.data.local.ReplyLogEntity
import com.example.data.local.ReplyStatus
import com.example.data.local.SettingsRepository
import com.example.ensureBackgroundAppCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "KrishnenduAutoReplySvc"
private const val DEDUP_WINDOW_MS = 60_000L

class AutoReplyNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Dedup cache: signature -> timestamp
    private val recentNotificationSignatures = ConcurrentHashMap<String, Long>()
    // Cooldown cache: "pkg|sender" -> last reply timestamp
    private val lastReplyPerContact = ConcurrentHashMap<String, Long>()

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return

        val notification = sbn.notification ?: return

        // Skip summary or ongoing notifications (e.g., "3 new messages", active calls, media)
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if ((notification.flags and Notification.FLAG_ONGOING_EVENT) != 0) return

        val replyAction = findReplyAction(notification) ?: return
        val remoteInputs = replyAction.remoteInputs ?: return
        if (remoteInputs.isEmpty()) return

        val extracted = extractMessageContent(notification) ?: return
        val (senderName, messageText, isGroup) = extracted
        if (messageText.isBlank()) return

        // Deduplicate identical re-posted notifications (common in WhatsApp/Messenger updates)
        val now = System.currentTimeMillis()
        pruneOldEntries(now)
        val signature = "$pkg|$senderName|$messageText"
        val prevTime = recentNotificationSignatures[signature]
        if (prevTime != null && (now - prevTime) < DEDUP_WINDOW_MS) {
            return
        }
        recentNotificationSignatures[signature] = now

        serviceScope.launch {
            handleIncomingMessage(
                packageName = pkg,
                senderName = senderName,
                messageText = messageText,
                isGroup = isGroup,
                replyAction = replyAction,
                remoteInputs = remoteInputs
            )
        }
    }

    private suspend fun handleIncomingMessage(
        packageName: String,
        senderName: String,
        messageText: String,
        isGroup: Boolean,
        replyAction: Notification.Action,
        remoteInputs: Array<RemoteInput>
    ) {
        val settingsRepo = SettingsRepository.getInstance(applicationContext)
        val autoReplyRepo = AutoReplyRepository.getInstance(applicationContext)
        val settings = settingsRepo.getSnapshot()

        if (!settings.masterEnabled) return

        val messagingApp = MessagingApp.fromPackageName(packageName)
        val isAppEnabled = if (messagingApp == MessagingApp.OTHER) {
            settings.autoDetectOtherApps
        } else {
            messagingApp.id in settings.enabledAppIds
        }
        if (!isAppEnabled) return

        if (isGroup && settings.skipGroupChats) {
            Log.d(TAG, "Skipping group message from $senderName in ${messagingApp.displayNameEn}")
            return
        }

        val contactKey = "$packageName|$senderName"
        val now = System.currentTimeMillis()
        val lastContactReply = lastReplyPerContact[contactKey]
        if (lastContactReply != null && (now - lastContactReply) < settings.cooldownSeconds * 1000L) {
            Log.d(TAG, "Cooldown active for $senderName on ${messagingApp.displayNameEn}")
            return
        }
        lastReplyPerContact[contactKey] = now

        val startTime = System.currentTimeMillis()
        try {
            // Check custom keyword rules first
            val rules = autoReplyRepo.getEnabledRulesSnapshot()
            val matchedRule = rules.firstOrNull { rule ->
                (rule.targetAppId == "ALL" || rule.targetAppId == messagingApp.id) &&
                    rule.keyword.isNotBlank() &&
                    messageText.contains(rule.keyword.trim(), ignoreCase = true)
            }

            val replyText: String
            val status: ReplyStatus

            if (matchedRule != null && !matchedRule.useAiEnhancement) {
                replyText = matchedRule.replyText
                status = ReplyStatus.RULE_MATCHED
            } else {
                val todayAiCount = autoReplyRepo.getTodayAiReplyCountSnapshot()
                if (todayAiCount >= com.example.monetization.MonetizationConfig.FREE_DAILY_AI_REPLIES) {
                    Log.i(TAG, "Daily free AI reply limit reached ($todayAiCount); skipping auto-reply.")
                    return
                }
                ensureBackgroundAppCheck(applicationContext)
                replyText = AiReplyEngine.generateReply(
                    senderName = senderName,
                    incomingMessage = messageText,
                    app = messagingApp,
                    settings = settings,
                    ruleHint = matchedRule?.replyText
                )
                status = ReplyStatus.SENT
            }

            if (settings.replyDelaySeconds > 0) {
                delay(settings.replyDelaySeconds * 1000L)
            }

            sendReplyViaRemoteInput(replyAction, remoteInputs, replyText)

            val latency = System.currentTimeMillis() - startTime
            autoReplyRepo.insertLog(
                ReplyLogEntity(
                    appId = messagingApp.id,
                    appDisplayName = messagingApp.displayNameEn,
                    senderName = senderName,
                    incomingMessage = messageText,
                    generatedReply = replyText,
                    status = status.name,
                    isGroupMessage = isGroup,
                    latencyMs = latency
                )
            )
            Log.i(TAG, "Auto-replied to $senderName via ${messagingApp.displayNameEn} in ${latency}ms")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to auto-reply via ${messagingApp.displayNameEn}", e)
            autoReplyRepo.insertLog(
                ReplyLogEntity(
                    appId = messagingApp.id,
                    appDisplayName = messagingApp.displayNameEn,
                    senderName = senderName,
                    incomingMessage = messageText,
                    generatedReply = "",
                    status = ReplyStatus.FAILED.name,
                    errorMessage = e.localizedMessage ?: "Auto-reply failed",
                    isGroupMessage = isGroup,
                    latencyMs = System.currentTimeMillis() - startTime
                )
            )
        }
    }

    private fun sendReplyViaRemoteInput(
        replyAction: Notification.Action,
        remoteInputs: Array<RemoteInput>,
        replyText: String
    ) {
        val intent = Intent()
        val bundle = Bundle()
        for (input in remoteInputs) {
            bundle.putCharSequence(input.resultKey, replyText)
        }
        RemoteInput.addResultsToIntent(remoteInputs, intent, bundle)
        replyAction.actionIntent.send(applicationContext, 0, intent)
    }

    private fun findReplyAction(notification: Notification): Notification.Action? {
        notification.actions?.firstOrNull { action ->
            action.remoteInputs?.isNotEmpty() == true
        }?.let { return it }

        val wearableExtender = Notification.WearableExtender(notification)
        return wearableExtender.actions.firstOrNull { action ->
            action.remoteInputs?.isNotEmpty() == true
        }
    }

    private data class ExtractedMessage(
        val sender: String,
        val message: String,
        val isGroup: Boolean
    )

    private fun extractMessageContent(notification: Notification): ExtractedMessage? {
        val extras = notification.extras ?: return null
        val isGroup = extras.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION, false)
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))
            ?.toString()?.trim().orEmpty()

        // Try MessagingStyle messages bundle for the newest message
        @Suppress("DEPRECATION")
        val messagesParcelables = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (!messagesParcelables.isNullOrEmpty()) {
            val lastBundle = messagesParcelables.lastOrNull() as? Bundle
            if (lastBundle != null) {
                val msgText = lastBundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                val msgSender = lastBundle.getCharSequence("sender")?.toString()?.trim()
                    ?: title.ifBlank { "Contact" }
                if (msgText.isNotBlank()) {
                    return ExtractedMessage(
                        sender = msgSender,
                        message = msgText,
                        isGroup = isGroup
                    )
                }
            }
        }

        if (text.isBlank()) return null
        // Ignore generic summary placeholders like "Checking for new messages"
        if (text.equals("Checking for new messages", ignoreCase = true)) return null

        return ExtractedMessage(
            sender = title.ifBlank { "Contact" },
            message = text,
            isGroup = isGroup
        )
    }

    private fun pruneOldEntries(now: Long) {
        if (recentNotificationSignatures.size > 100) {
            recentNotificationSignatures.entries.removeIf { (_, ts) -> now - ts > DEDUP_WINDOW_MS }
        }
        if (lastReplyPerContact.size > 100) {
            lastReplyPerContact.entries.removeIf { (_, ts) -> now - ts > 600_000L }
        }
    }

    companion object {
        fun isNotificationServiceEnabled(context: Context): Boolean {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val componentName = ComponentName(context, AutoReplyNotificationListenerService::class.java)
            return enabledListeners.split(":").any {
                ComponentName.unflattenFromString(it) == componentName
            }
        }

        fun openNotificationListenerSettings(context: Context) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
