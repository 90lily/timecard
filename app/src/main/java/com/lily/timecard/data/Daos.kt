package com.lily.timecard.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {
    @Query("SELECT * FROM members ORDER BY userId")
    fun observeAll(): Flow<List<Member>>

    @Query("SELECT * FROM members ORDER BY userId")
    suspend fun getAll(): List<Member>

    @Query("SELECT * FROM members WHERE cardId = :cardId LIMIT 1")
    suspend fun findByCardId(cardId: String): Member?

    @Query("SELECT * FROM members WHERE userId = :userId LIMIT 1")
    suspend fun findByUserId(userId: String): Member?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(member: Member)

    @Delete
    suspend fun delete(member: Member)
}

@Dao
interface RecordDao {
    @Query("SELECT * FROM records WHERE date BETWEEN :from AND :to ORDER BY date DESC, name ASC")
    fun observeByDateRange(from: String, to: String): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM records WHERE date BETWEEN :from AND :to ORDER BY date ASC, name ASC")
    suspend fun getByDateRange(from: String, to: String): List<AttendanceRecord>

    @Query("SELECT * FROM records WHERE cardId = :cardId AND date = :date LIMIT 1")
    suspend fun find(cardId: String, date: String): AttendanceRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: AttendanceRecord)
}
