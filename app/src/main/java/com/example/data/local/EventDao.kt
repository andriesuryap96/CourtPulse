package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EventDao {

    @Query("SELECT * FROM events ORDER BY CASE WHEN status = 'ACTIVE' THEN 0 ELSE 1 END, updatedAtMs DESC")
    fun observeAllEvents(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :eventId LIMIT 1")
    fun observeEventById(eventId: Long): Flow<EventEntity?>

    @Query("SELECT * FROM events WHERE id = :eventId LIMIT 1")
    suspend fun getEventById(eventId: Long): EventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: EventEntity): Long

    @Update
    suspend fun updateEvent(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :eventId")
    suspend fun deleteEventById(eventId: Long)

    @Query("SELECT * FROM event_participants WHERE eventId = :eventId ORDER BY seed ASC")
    fun observeParticipants(eventId: Long): Flow<List<EventParticipantEntity>>

    @Query("SELECT * FROM event_participants WHERE eventId = :eventId ORDER BY seed ASC")
    suspend fun getParticipants(eventId: Long): List<EventParticipantEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParticipants(participants: List<EventParticipantEntity>): List<Long>

    @Update
    suspend fun updateParticipant(participant: EventParticipantEntity)

    @Update
    suspend fun updateParticipants(participants: List<EventParticipantEntity>)

    @Query("SELECT * FROM event_fixtures WHERE eventId = :eventId ORDER BY roundNumber ASC, courtNumber ASC, bracketSlot ASC, id ASC")
    fun observeFixtures(eventId: Long): Flow<List<EventFixtureEntity>>

    @Query("SELECT * FROM event_fixtures WHERE eventId = :eventId ORDER BY roundNumber ASC, courtNumber ASC, bracketSlot ASC, id ASC")
    suspend fun getFixtures(eventId: Long): List<EventFixtureEntity>

    @Query("SELECT * FROM event_fixtures WHERE id = :fixtureId LIMIT 1")
    suspend fun getFixtureById(fixtureId: Long): EventFixtureEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFixture(fixture: EventFixtureEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFixtures(fixtures: List<EventFixtureEntity>): List<Long>

    @Update
    suspend fun updateFixture(fixture: EventFixtureEntity)

    @Query("DELETE FROM event_fixtures WHERE eventId = :eventId AND stage IN ('QF','SF','FINAL','THIRD_PLACE')")
    suspend fun deleteKnockoutFixtures(eventId: Long)
}
