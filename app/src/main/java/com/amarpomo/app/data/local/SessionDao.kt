package com.amarpomo.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query(
        "SELECT * FROM sessions WHERE startedAtEpochMs >= :startEpochMs AND startedAtEpochMs < :endEpochMs " +
            "ORDER BY startedAtEpochMs DESC"
    )
    fun observeInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startedAtEpochMs DESC")
    fun observeAll(): Flow<List<SessionEntity>>
}
