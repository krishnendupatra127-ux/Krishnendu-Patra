package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class AutoReplyRepository private constructor(private val dao: AppDao) {

    val allLogs: Flow<List<ReplyLogEntity>> = dao.observeAllLogs()

    val allRules: Flow<List<AutoReplyRuleEntity>> = dao.observeAllRules()

    val allSpamRules: Flow<List<SpamRuleEntity>> = dao.observeAllSpamRules()

    val allCallLogs: Flow<List<CallLogEntity>> = dao.observeAllCallLogs()

    fun observeTodayReplyCount(): Flow<Int> = dao.observeTodayReplyCount(startOfTodayMillis())

    fun observeTodayAiReplyCount(): Flow<Int> = dao.observeTodayAiReplyCount(startOfTodayMillis())

    suspend fun getTodayAiReplyCountSnapshot(): Int = dao.getTodayAiReplyCountSnapshot(startOfTodayMillis())

    fun observeTodayCallScanCount(): Flow<Int> = dao.observeTodayCallLogCount(startOfTodayMillis())

    private fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    suspend fun insertLog(log: ReplyLogEntity): Long = dao.insertLog(log)

    suspend fun deleteLog(id: Long) = dao.deleteLogById(id)

    suspend fun clearAllLogs() = dao.clearAllLogs()

    suspend fun getEnabledRulesSnapshot(): List<AutoReplyRuleEntity> = dao.getEnabledRulesSnapshot()

    suspend fun insertRule(rule: AutoReplyRuleEntity): Long = dao.insertRule(rule)

    suspend fun updateRule(rule: AutoReplyRuleEntity) = dao.updateRule(rule)

    suspend fun deleteRule(id: Long) = dao.deleteRuleById(id)

    suspend fun getEnabledSpamRulesSnapshot(): List<SpamRuleEntity> = dao.getEnabledSpamRulesSnapshot()

    suspend fun insertSpamRule(rule: SpamRuleEntity): Long = dao.insertSpamRule(rule)

    suspend fun updateSpamRule(rule: SpamRuleEntity) = dao.updateSpamRule(rule)

    suspend fun deleteSpamRule(id: Long) = dao.deleteSpamRuleById(id)

    suspend fun countRecentCallsFromNumber(phoneNumber: String, sinceMillis: Long): Int =
        dao.countRecentCallsFromNumber(phoneNumber, sinceMillis)

    suspend fun insertCallLog(log: CallLogEntity): Long = dao.insertCallLog(log)

    suspend fun deleteCallLog(id: Long) = dao.deleteCallLogById(id)

    suspend fun clearAllCallLogs() = dao.clearAllCallLogs()

    companion object {
        @Volatile
        private var INSTANCE: AutoReplyRepository? = null

        fun getInstance(context: Context): AutoReplyRepository {
            return INSTANCE ?: synchronized(this) {
                val db = KrishnenduDatabase.getInstance(context.applicationContext)
                INSTANCE ?: AutoReplyRepository(db.appDao()).also { INSTANCE = it }
            }
        }
    }
}
