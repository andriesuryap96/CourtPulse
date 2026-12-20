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
