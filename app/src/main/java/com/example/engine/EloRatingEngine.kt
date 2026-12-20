package com.example.engine

import com.example.data.local.MatchEntity
import com.example.model.HeadToHeadSummary
import com.example.model.MatchConfig
import kotlin.math.pow
import kotlin.math.roundToInt

object EloRatingEngine {

    const val DEFAULT_RATING = 1200

    fun expectedScore(ratingA: Double, ratingB: Double): Double =
        1.0 / (1.0 + 10.0.pow((ratingB - ratingA) / 400.0))

    /**
     * Returns pair of (newRatingA, newRatingB) given actualScoreA (1.0 win, 0.5 draw, 0.0 loss).
     */
    fun calculateUpdate(
        ratingA: Int,
        ratingB: Int,
        actualScoreA: Double,
        isTournament: Boolean = false
    ): Pair<Int, Int> {
        val k = if (isTournament) 32.0 else 24.0
        val expA = expectedScore(ratingA.toDouble(), ratingB.toDouble())
        val delta = (k * (actualScoreA - expA)).roundToInt()
        val newA = (ratingA + delta).coerceAtLeast(600)
        val newB = (ratingB - delta).coerceAtLeast(600)
        return newA to newB
    }

    fun computeHeadToHead(
        playerAId: Long,
        playerAName: String,
        playerBId: Long,
        playerBName: String,
        matches: List<Pair<MatchEntity, MatchConfig>>
    ): HeadToHeadSummary {
        var total = 0
        var winsA = 0
        var winsB = 0
        var draws = 0
        var ptsA = 0
        var ptsB = 0
        var together = 0
        var togetherWins = 0

        matches.forEach { (entity, cfg) ->
            if (entity.status != "COMPLETED") return@forEach
            val teamAIds = listOfNotNull(cfg.linkedPlayerA1Id, cfg.linkedPlayerA2Id)
            val teamBIds = listOfNotNull(cfg.linkedPlayerB1Id, cfg.linkedPlayerB2Id)

            val aInA = playerAId in teamAIds
            val aInB = playerAId in teamBIds
            val bInA = playerBId in teamAIds
            val bInB = playerBId in teamBIds

            if ((aInA && bInA) || (aInB && bInB)) {
                together++
                val won = (aInA && entity.winnerTeam == "TEAM_A") || (aInB && entity.winnerTeam == "TEAM_B")
                if (won) togetherWins++
            } else if ((aInA && bInB) || (aInB && bInA)) {
                total++
                if (entity.isDraw) {
                    draws++
                } else if ((aInA && entity.winnerTeam == "TEAM_A") || (aInB && entity.winnerTeam == "TEAM_B")) {
                    winsA++
                } else {
                    winsB++
                }
                if (aInA) {
                    ptsA += entity.totalPointsA
                    ptsB += entity.totalPointsB
                } else {
                    ptsA += entity.totalPointsB
                    ptsB += entity.totalPointsA
                }
            }
        }

        return HeadToHeadSummary(
            playerAName = playerAName,
            playerBName = playerBName,
            totalMatches = total,
            winsA = winsA,
            winsB = winsB,
            draws = draws,
            pointsA = ptsA,
            pointsB = ptsB,
            asPartnersMatches = together,
            asPartnersWins = togetherWins
        )
    }
}
