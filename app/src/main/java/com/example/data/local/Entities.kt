package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ReplyStatus {
    SENT,
    SIMULATED,
    RULE_MATCHED,
    FAILED
}

enum class SpamRuleType {
    BLOCK,
    ALLOW
}

enum class CallVerdict {
    BLOCKED,
    SILENCED,
    ALLOWED,
    CHECKED
}

@Entity(tableName = "reply_logs")
data class ReplyLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val appId: String,
    val appDisplayName: String,
    val senderName: String,
    val incomingMessage: String,
    val generatedReply: String,
    val status: String,
    val errorMessage: String? = null,
    val isGroupMessage: Boolean = false,
    val latencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "auto_reply_rules")
data class AutoReplyRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val keyword: String,
    val replyText: String,
    val useAiEnhancement: Boolean = false,
    val targetAppId: String = "ALL",
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "spam_rules")
data class SpamRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val pattern: String,
    val isPrefix: Boolean = false,
    val ruleType: String = SpamRuleType.BLOCK.name,
    val label: String = "",
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val phoneNumber: String,
    val callerName: String = "",
    val verdict: String,
    val riskScore: Int = 0,
    val category: String = "",
    val reason: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
