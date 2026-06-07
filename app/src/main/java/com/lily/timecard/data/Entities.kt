package com.lily.timecard.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "members")
data class Member(
    @PrimaryKey val userId: String,
    val name: String,
    val cardId: String
)

@Entity(tableName = "records", primaryKeys = ["cardId", "date"])
data class AttendanceRecord(
    val cardId: String,
    val date: String,
    val userId: String,
    val name: String,
    val inTime: String? = null,
    val outTime: String? = null
)
