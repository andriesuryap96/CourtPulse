package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MatchDao {

    @Query("SELECT * FROM matches WHERE status = 'IN_PROGRESS' ORDER BY createdAtMs DESC LIMIT 1")
    fun observeActiveMatch(): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE status = 'COMPLETED' ORDER BY completedAtMs DESC, createdAtMs DESC")
    fun observeCompletedMatches(): Flow<List<MatchEntity>>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    fun observeMatchById(matchId: Long): Flow<MatchEntity?>

    @Query("SELECT * FROM matches WHERE id = :matchId LIMIT 1")
    suspend fun getMatchById(matchId: Long): MatchEntity?

    @Query("SELECT * FROM point_events WHERE matchId = :matchId ORDER BY sequenceIndex ASC")
    fun observePointsForMatch(matchId: Long): Flow<List<PointEventEntity>>

    @Query("SELECT * FROM point_events WHERE matchId = :matchId ORDER BY sequenceIndex ASC")
    suspend fun getPointsForMatch(matchId: Long): List<PointEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(match: MatchEntity): Long

    @Update
    suspend fun updateMatch(match: MatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPoint(point: PointEventEntity): Long

    @Query("UPDATE point_events SET statTag = :statTag WHERE id = :pointId")
    suspend fun updatePointTag(pointId: Long, statTag: String)

    @Query("DELETE FROM point_events WHERE matchId = :matchId AND sequenceIndex = (SELECT MAX(sequenceIndex) FROM point_events WHERE matchId = :matchId)")
    suspend fun deleteLastPoint(matchId: Long)

    @Query("DELETE FROM point_events WHERE matchId = :matchId")
    suspend fun clearPointsForMatch(matchId: Long)

    @Query("DELETE FROM matches WHERE id = :matchId")
    suspend fun deleteMatchById(matchId: Long)
}
