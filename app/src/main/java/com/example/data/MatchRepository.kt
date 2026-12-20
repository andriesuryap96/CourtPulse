package com.example.data

import com.example.data.local.MatchDao
import com.example.data.local.MatchEntity
import com.example.data.local.PointEventEntity
import com.example.engine.ScoringEngine
import com.example.model.MatchConfig
import com.example.model.MatchSnapshot
import com.example.model.MatchStatus
import com.example.model.PointEventData
import com.example.model.Sport
import com.example.model.StatTag
import com.example.model.TeamSide
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class LoadedMatch(
    val entity: MatchEntity,
    val config: MatchConfig,
    val pointEntities: List<PointEventEntity>,
    val snapshot: MatchSnapshot
)

class MatchRepository(private val dao: MatchDao) {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val configAdapter = moshi.adapter(MatchConfig::class.java)

    val activeMatch: Flow<MatchEntity?> = dao.observeActiveMatch()
    val completedMatches: Flow<List<MatchEntity>> = dao.observeCompletedMatches()

    fun encodeConfig(config: MatchConfig): String = configAdapter.toJson(config)

    fun decodeConfig(json: String): MatchConfig =
        runCatching { configAdapter.fromJson(json) }.getOrNull() ?: MatchConfig()

    suspend fun createMatch(config: MatchConfig): Long {
        val now = System.currentTimeMillis()
        val initialSnapshot = ScoringEngine.evaluate(config, emptyList())
        val entity = MatchEntity(
            sport = config.sport.name,
            status = MatchStatus.IN_PROGRESS.name,
            configJson = encodeConfig(config),
            teamAName = config.displayName(TeamSide.TEAM_A),
            teamBName = config.displayName(TeamSide.TEAM_B),
            winnerTeam = null,
            isDraw = false,
            finalScoreSummary = initialSnapshot.finalScoreSummary,
            formatBadge = config.formatBadgeText(),
            totalPointsA = 0,
            totalPointsB = 0,
            durationSeconds = 0L,
            createdAtMs = now,
            completedAtMs = null
        )
        return dao.insertMatch(entity)
    }

    suspend fun loadMatch(matchId: Long): LoadedMatch? {
        val entity = dao.getMatchById(matchId) ?: return null
        val config = decodeConfig(entity.configJson)
        val pointEntities = dao.getPointsForMatch(matchId)
        val snapshot = ScoringEngine.evaluate(config, pointEntities.map { it.toData() })
        return LoadedMatch(entity, config, pointEntities, snapshot)
    }

    fun observeMatch(matchId: Long): Flow<MatchEntity?> = dao.observeMatchById(matchId)

    fun observePoints(matchId: Long): Flow<List<PointEventEntity>> = dao.observePointsForMatch(matchId)

    fun observeLoadedMatch(matchId: Long): Flow<LoadedMatch?> =
        dao.observeMatchById(matchId).map { entity ->
            if (entity == null) null
            else {
                val config = decodeConfig(entity.configJson)
                val pointEntities = dao.getPointsForMatch(matchId)
                val snapshot = ScoringEngine.evaluate(config, pointEntities.map { it.toData() })
                LoadedMatch(entity, config, pointEntities, snapshot)
            }
        }

    suspend fun addPoint(
        matchId: Long,
        sequenceIndex: Int,
        winnerTeam: TeamSide,
        serverTeam: TeamSide,
        serverPlayerIndex: Int,
        wasSecondServe: Boolean,
        statTag: StatTag,
        elapsedMatchSeconds: Long
    ): Long {
        return dao.insertPoint(
            PointEventEntity(
                matchId = matchId,
                sequenceIndex = sequenceIndex,
                winnerTeam = winnerTeam.name,
                serverTeam = serverTeam.name,
                serverPlayerIndex = serverPlayerIndex,
                wasSecondServe = wasSecondServe,
                statTag = statTag.name,
                timestampMs = System.currentTimeMillis(),
                elapsedMatchSeconds = elapsedMatchSeconds
            )
        )
    }

    suspend fun updatePointTag(pointId: Long, tag: StatTag) {
        dao.updatePointTag(pointId, tag.name)
    }

    suspend fun undoLastPoint(matchId: Long) {
        dao.deleteLastPoint(matchId)
    }

    suspend fun clearPoints(matchId: Long) {
        dao.clearPointsForMatch(matchId)
    }

    suspend fun updateMatchSnapshot(
        entity: MatchEntity,
        config: MatchConfig,
        snapshot: MatchSnapshot,
        durationSeconds: Long,
        forceComplete: Boolean = false
    ): MatchEntity {
        val completed = snapshot.isMatchOver || forceComplete
        val updated = entity.copy(
            configJson = encodeConfig(config),
            teamAName = config.displayName(TeamSide.TEAM_A),
            teamBName = config.displayName(TeamSide.TEAM_B),
            formatBadge = config.formatBadgeText(),
            status = if (completed) MatchStatus.COMPLETED.name else MatchStatus.IN_PROGRESS.name,
            winnerTeam = snapshot.winnerTeam?.name,
            isDraw = snapshot.isDraw,
            finalScoreSummary = snapshot.finalScoreSummary,
            totalPointsA = snapshot.stats.teamA.totalPointsWon,
            totalPointsB = snapshot.stats.teamB.totalPointsWon,
            durationSeconds = durationSeconds,
            completedAtMs = if (completed) (entity.completedAtMs ?: System.currentTimeMillis()) else null
        )
        dao.updateMatch(updated)
        return updated
    }

    suspend fun abandonMatch(matchId: Long) {
        val entity = dao.getMatchById(matchId) ?: return
        dao.updateMatch(entity.copy(status = MatchStatus.ABANDONED.name))
    }

    suspend fun deleteMatch(matchId: Long) {
        dao.deleteMatchById(matchId)
    }

    fun sportFromName(name: String): Sport =
        runCatching { Sport.valueOf(name) }.getOrDefault(Sport.PADEL)
}

fun PointEventEntity.toData(): PointEventData = PointEventData(
    sequenceIndex = sequenceIndex,
    winnerTeam = runCatching { TeamSide.valueOf(winnerTeam) }.getOrDefault(TeamSide.TEAM_A),
    serverTeam = runCatching { TeamSide.valueOf(serverTeam) }.getOrDefault(TeamSide.TEAM_A),
    serverPlayerIndex = serverPlayerIndex,
    wasSecondServe = wasSecondServe,
    statTag = runCatching { StatTag.valueOf(statTag) }.getOrDefault(StatTag.NONE),
    timestampMs = timestampMs,
    elapsedMatchSeconds = elapsedMatchSeconds
)
