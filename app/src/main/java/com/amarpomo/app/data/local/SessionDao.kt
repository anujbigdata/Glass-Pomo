package com.amarpomo.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<SessionEntity>)

    @Query("DELETE FROM sessions")
    suspend fun deleteAll()

    @Query("SELECT * FROM sessions ORDER BY startedAtEpochMs DESC")
    suspend fun loadAll(): List<SessionEntity>

    @Query(
        "SELECT * FROM sessions WHERE startedAtEpochMs >= :startEpochMs AND startedAtEpochMs < :endEpochMs " +
            "ORDER BY startedAtEpochMs DESC"
    )
    fun observeInRange(startEpochMs: Long, endEpochMs: Long): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startedAtEpochMs DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Transaction
    suspend fun replaceAll(entities: List<SessionEntity>) {
        deleteAll()
        insertAll(entities)
    }
}
