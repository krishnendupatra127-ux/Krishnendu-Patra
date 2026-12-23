package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Auto-reply logs
    @Query("SELECT * FROM reply_logs ORDER BY timestamp DESC")
    fun observeAllLogs(): Flow<List<ReplyLogEntity>>

    @Query("SELECT COUNT(*) FROM reply_logs WHERE timestamp >= :startOfDayMillis AND status != 'FAILED'")
    fun observeTodayReplyCount(startOfDayMillis: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ReplyLogEntity): Long

    @Query("DELETE FROM reply_logs WHERE id = :id")
    suspend fun deleteLogById(id: Long)

    @Query("DELETE FROM reply_logs")
    suspend fun clearAllLogs()

    // Auto-reply keyword rules
    @Query("SELECT * FROM auto_reply_rules ORDER BY createdAt DESC")
    fun observeAllRules(): Flow<List<AutoReplyRuleEntity>>

    @Query("SELECT * FROM auto_reply_rules WHERE isEnabled = 1 ORDER BY createdAt DESC")
    suspend fun getEnabledRulesSnapshot(): List<AutoReplyRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: AutoReplyRuleEntity): Long

    @Update
    suspend fun updateRule(rule: AutoReplyRuleEntity)

    @Query("DELETE FROM auto_reply_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    // Spam call rules (blocklist / allowlist)
    @Query("SELECT * FROM spam_rules ORDER BY createdAt DESC")
    fun observeAllSpamRules(): Flow<List<SpamRuleEntity>>

    @Query("SELECT * FROM spam_rules WHERE isEnabled = 1 ORDER BY createdAt DESC")
    suspend fun getEnabledSpamRulesSnapshot(): List<SpamRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSpamRule(rule: SpamRuleEntity): Long

    @Update
    suspend fun updateSpamRule(rule: SpamRuleEntity)

    @Query("DELETE FROM spam_rules WHERE id = :id")
    suspend fun deleteSpamRuleById(id: Long)

    // Screened call logs
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun observeAllCallLogs(): Flow<List<CallLogEntity>>

    @Query("SELECT COUNT(*) FROM call_logs WHERE phoneNumber = :phoneNumber AND timestamp >= :sinceMillis")
    suspend fun countRecentCallsFromNumber(phoneNumber: String, sinceMillis: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(log: CallLogEntity): Long

    @Query("SELECT COUNT(*) FROM reply_logs WHERE timestamp >= :startOfDayMillis AND status IN ('SENT', 'SIMULATED')")
    fun observeTodayAiReplyCount(startOfDayMillis: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM reply_logs WHERE timestamp >= :startOfDayMillis AND status IN ('SENT', 'SIMULATED')")
    suspend fun getTodayAiReplyCountSnapshot(startOfDayMillis: Long): Int

    @Query("SELECT COUNT(*) FROM call_logs WHERE timestamp >= :startOfDayMillis")
    fun observeTodayCallLogCount(startOfDayMillis: Long): Flow<Int>

    @Query("DELETE FROM call_logs WHERE id = :id")
    suspend fun deleteCallLogById(id: Long)

    @Query("DELETE FROM call_logs")
    suspend fun clearAllCallLogs()
}
