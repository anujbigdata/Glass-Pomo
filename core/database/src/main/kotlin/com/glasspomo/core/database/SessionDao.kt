package com.glasspomo.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: SessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(sessions: List<SessionEntity>)

    @Update
    suspend fun update(session: SessionEntity)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun loadById(id: Long): SessionEntity?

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
