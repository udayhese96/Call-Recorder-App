package com.raamgroup.salesrecorder.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.raamgroup.salesrecorder.CallLog

@Dao
interface CallLogDao {
    @Insert
    suspend fun insert(callLog: CallLog): Long

    @Update
    suspend fun update(callLog: CallLog)

    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    suspend fun getAll(): List<CallLog>

    @Query("DELETE FROM call_logs WHERE timestamp < :sevenDaysAgo")
    suspend fun deleteOldLogs(sevenDaysAgo: Long)
}
