package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "matches")
data class MatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sport: String,
    val status: String,
    val configJson: String,
    val teamAName: String,
    val teamBName: String,
    val winnerTeam: String?,
    val isDraw: Boolean,
    val finalScoreSummary: String,
    val formatBadge: String,
    val totalPointsA: Int,
    val totalPointsB: Int,
    val durationSeconds: Long,
    val createdAtMs: Long,
    val completedAtMs: Long?
)

@Entity(
    tableName = "point_events",
    foreignKeys = [
        ForeignKey(
            entity = MatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["matchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["matchId"])]
)
data class PointEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val matchId: Long,
    val sequenceIndex: Int,
    val winnerTeam: String,
    val serverTeam: String,
    val serverPlayerIndex: Int,
    val wasSecondServe: Boolean,
    val statTag: String,
    val timestampMs: Long,
    val elapsedMatchSeconds: Long
)

@Entity(tableName = "players")
data class PlayerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val remoteId: String? = null,
    val displayName: String,
    val nickname: String = "",
    val gender: String = "UNSPECIFIED",
    val preferredSport: String = "PADEL",
    val eloTennis: Int = 1200,
    val eloPadel: Int = 1200,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rating_history",
    foreignKeys = [
        ForeignKey(
            entity = PlayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["playerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["playerId"])]
)
data class RatingHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val playerId: Long,
    val matchId: Long?,
    val sport: String,
    val ratingBefore: Int,
    val ratingAfter: Int,
    val delta: Int,
    val timestampMs: Long
)

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val remoteId: String? = null,
    val roomCode: String? = null,
    val title: String,
    val sport: String,
    val eventType: String,
    val partnerMode: String = "FIXED_PARTNER",
    val courtsCount: Int = 2,
    val groupCount: Int = 2,
    val advancePerGroup: Int = 2,
    val includeThirdPlace: Boolean = false,
    val byeCompensation: Boolean = true,
    val totalRounds: Int = 5,
    val currentRound: Int = 1,
    val fixtureConfigJson: String,
    val status: String = "ACTIVE",
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "event_participants",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["eventId"])]
)
data class EventParticipantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventId: Long,
    val seed: Int,
    val groupIndex: Int? = null,
    val teamLabel: String,
    val player1Id: Long? = null,
    val player2Id: Long? = null,
    val player1Name: String,
    val player2Name: String = "",
    val player1Gender: String = "UNSPECIFIED",
    val player2Gender: String = "UNSPECIFIED",
    val byesCount: Int = 0,
    val bonusCompPoints: Int = 0
)

@Entity(
    tableName = "event_fixtures",
    foreignKeys = [
        ForeignKey(
            entity = EventEntity::class,
            parentColumns = ["id"],
            childColumns = ["eventId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["eventId"])]
)
data class EventFixtureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val eventId: Long,
    val stage: String,
    val roundNumber: Int,
    val courtNumber: Int,
    val groupIndex: Int? = null,
    val bracketSlot: Int = 0,
    val nextFixtureId: Long? = null,
    val nextSlotIsTeamA: Boolean = true,
    val sideAParticipantIdsJson: String,
    val sideBParticipantIdsJson: String,
    val sideALabel: String,
    val sideBLabel: String,
    val linkedMatchId: Long? = null,
    val scoreA: Int? = null,
    val scoreB: Int? = null,
    val winnerSide: String? = null,
    val isDraw: Boolean = false,
    val status: String = "PENDING"
)
