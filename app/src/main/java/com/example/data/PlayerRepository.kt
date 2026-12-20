package com.example.data

import com.example.data.local.PlayerDao
import com.example.data.local.PlayerEntity
import com.example.data.local.RatingHistoryEntity
import com.example.engine.EloRatingEngine
import com.example.model.Gender
import com.example.model.MatchConfig
import com.example.model.Sport
import com.example.model.TeamSide
import kotlinx.coroutines.flow.Flow

class PlayerRepository(private val playerDao: PlayerDao) {

    val allPlayers: Flow<List<PlayerEntity>> = playerDao.observeAllPlayers()

    fun observePlayer(id: Long): Flow<PlayerEntity?> = playerDao.observePlayerById(id)

    fun observeRatingHistory(id: Long): Flow<List<RatingHistoryEntity>> = playerDao.observeRatingHistory(id)

    suspend fun getAllPlayers(): List<PlayerEntity> = playerDao.getAllPlayers()

    suspend fun addPlayer(
        displayName: String,
        nickname: String,
        gender: Gender,
        preferredSport: Sport
    ): Long {
        return playerDao.insertPlayer(
            PlayerEntity(
                displayName = displayName.trim(),
                nickname = nickname.trim(),
                gender = gender.name,
                preferredSport = preferredSport.name
            )
        )
    }

    suspend fun updatePlayer(player: PlayerEntity) {
        playerDao.updatePlayer(player.copy(updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun deletePlayer(id: Long) {
        playerDao.deletePlayerById(id)
    }

    /**
     * Applies ELO updates once per completed match for any linked player profiles.
     */
    suspend fun recordMatchResultForPlayers(
        matchId: Long,
        config: MatchConfig,
        winnerTeam: TeamSide?,
        isDraw: Boolean,
        isTournament: Boolean
    ) {
        if (playerDao.hasRatingForMatch(matchId)) return
        val idsA = listOfNotNull(config.linkedPlayerA1Id, config.linkedPlayerA2Id).distinct()
        val idsB = listOfNotNull(config.linkedPlayerB1Id, config.linkedPlayerB2Id).distinct()
        if (idsA.isEmpty() && idsB.isEmpty()) return

        val playersA = idsA.mapNotNull { playerDao.getPlayerById(it) }
        val playersB = idsB.mapNotNull { playerDao.getPlayerById(it) }

        val isTennis = config.sport == Sport.TENNIS
        val avgA = if (playersA.isNotEmpty()) {
            playersA.map { if (isTennis) it.eloTennis else it.eloPadel }.average().toInt()
        } else EloRatingEngine.DEFAULT_RATING
        val avgB = if (playersB.isNotEmpty()) {
            playersB.map { if (isTennis) it.eloTennis else it.eloPadel }.average().toInt()
        } else EloRatingEngine.DEFAULT_RATING

        val scoreA = when {
            isDraw -> 0.5
            winnerTeam == TeamSide.TEAM_A -> 1.0
            else -> 0.0
        }
        val (newAvgA, newAvgB) = EloRatingEngine.calculateUpdate(avgA, avgB, scoreA, isTournament)
        val deltaA = newAvgA - avgA
        val deltaB = newAvgB - avgB
        val now = System.currentTimeMillis()

        playersA.forEach { p ->
            val before = if (isTennis) p.eloTennis else p.eloPadel
            val after = (before + deltaA).coerceAtLeast(600)
            playerDao.updatePlayer(
                p.copy(
                    eloTennis = if (isTennis) after else p.eloTennis,
                    eloPadel = if (!isTennis) after else p.eloPadel,
                    matchesPlayed = p.matchesPlayed + 1,
                    wins = p.wins + if (!isDraw && winnerTeam == TeamSide.TEAM_A) 1 else 0,
                    losses = p.losses + if (!isDraw && winnerTeam == TeamSide.TEAM_B) 1 else 0,
                    draws = p.draws + if (isDraw) 1 else 0,
                    updatedAtMs = now
                )
            )
            playerDao.insertRatingHistory(
                RatingHistoryEntity(
                    playerId = p.id,
                    matchId = matchId,
                    sport = config.sport.name,
                    ratingBefore = before,
                    ratingAfter = after,
                    delta = after - before,
                    timestampMs = now
                )
            )
        }

        playersB.forEach { p ->
            val before = if (isTennis) p.eloTennis else p.eloPadel
            val after = (before + deltaB).coerceAtLeast(600)
            playerDao.updatePlayer(
                p.copy(
                    eloTennis = if (isTennis) after else p.eloTennis,
                    eloPadel = if (!isTennis) after else p.eloPadel,
                    matchesPlayed = p.matchesPlayed + 1,
                    wins = p.wins + if (!isDraw && winnerTeam == TeamSide.TEAM_B) 1 else 0,
                    losses = p.losses + if (!isDraw && winnerTeam == TeamSide.TEAM_A) 1 else 0,
                    draws = p.draws + if (isDraw) 1 else 0,
                    updatedAtMs = now
                )
            )
            playerDao.insertRatingHistory(
                RatingHistoryEntity(
                    playerId = p.id,
                    matchId = matchId,
                    sport = config.sport.name,
                    ratingBefore = before,
                    ratingAfter = after,
                    delta = after - before,
                    timestampMs = now
                )
            )
        }
    }
}
