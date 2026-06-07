package com.lily.timecard.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Repository(context: Context) {
    private val db = AppDatabase.get(context)
    val memberDao = db.memberDao()
    val recordDao = db.recordDao()
    val settings = Settings(context)

    sealed class StampResult {
        data class Success(val member: Member, val mode: StampMode, val time: String) : StampResult()
        object UnknownCard : StampResult()
    }

    enum class StampMode { IN, OUT }

    suspend fun stampByCardId(cardId: String, mode: StampMode): StampResult {
        val member = memberDao.findByCardId(cardId) ?: return StampResult.UnknownCard
        val now = Date()
        val dateStr = dateFormat.format(now)
        val timeStr = timeFormat.format(now)
        val existing = recordDao.find(cardId, dateStr)
        val record = (existing ?: AttendanceRecord(
            cardId = cardId, date = dateStr, userId = member.userId, name = member.name
        )).let {
            if (mode == StampMode.IN) it.copy(inTime = timeStr) else it.copy(outTime = timeStr)
        }
        recordDao.upsert(record)
        return StampResult.Success(member, mode, timeStr)
    }

    companion object {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.JAPAN)
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.JAPAN)
    }
}
