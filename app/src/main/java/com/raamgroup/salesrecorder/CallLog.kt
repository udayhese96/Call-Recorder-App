package com.raamgroup.salesrecorder

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "call_logs")
data class CallLog(
    @PrimaryKey(autoGenerate = true) var id: Long = 0,
    val userName: String,
    val phoneNumber: String?,
    val type: String,
    val callDurationSeconds: Long,
    val timestamp: Long = System.currentTimeMillis(),
    var localFilePath: String? = null,
    var uploadUrl: String? = null,
    var uploadStatus: String = "Not Recorded",
    val simSlot: Int = -1
)
