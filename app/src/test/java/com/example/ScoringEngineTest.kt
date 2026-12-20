package com.example

import com.example.engine.ScoringEngine
import com.example.model.DeuceRule
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.PointEventData
import com.example.model.PointsServeRule
import com.example.model.RaceToCapRule
import com.example.model.StatTag
import com.example.model.TeamSide
import com.example.model.TotalGamesTieRule
import com.example.model.TotalPointsTieRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoringEngineTest {

    private fun pts(vararg winners: TeamSide): List<PointEventData> =
        winners.mapIndexed { idx, w ->
            PointEventData(
                sequenceIndex = idx,
                winnerTeam = w,
                serverTeam = TeamSide.TEAM_A,
                serverPlayerIndex = 0,
                wasSecondServe = false,
                statTag = StatTag.NONE,
                timestampMs = idx * 1000L,
                elapsedMatchSeconds = idx.toLong()
            )
        }

    @Test
    fun goldenPoint_triggersImmediateDecidingPointAt40_40() {
        val config = MatchConfig(
            matchMode = MatchMode.RACE_TO_GAMES,
            targetGames = 4,
            deuceRule = DeuceRule.GOLDEN_POINT
        )
        val deuce = ScoringEngine.evaluate(
            config,
            pts(
                TeamSide.TEAM_A, TeamSide.TEAM_A, TeamSide.TEAM_A,
                TeamSide.TEAM_B, TeamSide.TEAM_B, TeamSide.TEAM_B
            )
        )
        assertTrue(deuce.isDecidingPoint)
        assertEquals("GP", deuce.displayScoreA)
        assertEquals("GP", deuce.displayScoreB)

        val afterGP = ScoringEngine.evaluate(
            config,
            pts(
                TeamSide.TEAM_A, TeamSide.TEAM_A, TeamSide.TEAM_A,
                TeamSide.TEAM_B, TeamSide.TEAM_B, TeamSide.TEAM_B,
                TeamSide.TEAM_B
            )
        )
        assertEquals(0, afterGP.currentGamesA)
        assertEquals(1, afterGP.currentGamesB)
    }

    @Test
    fun oneDeuceThenGolden_allowsOneAdvantageThenSuddenDeath() {
        val config = MatchConfig(
            matchMode = MatchMode.RACE_TO_GAMES,
            targetGames = 4,
            deuceRule = DeuceRule.ONE_DEUCE_GOLDEN
        )
        // 1st deuce (40-40) -> NOT deciding yet
        val d1 = ScoringEngine.evaluate(
            config,
            pts(
                TeamSide.TEAM_A, TeamSide.TEAM_A, TeamSide.TEAM_A,
                TeamSide.TEAM_B, TeamSide.TEAM_B, TeamSide.TEAM_B
            )
        )
        assertFalse(d1.isDecidingPoint)
        assertEquals(1, d1.deuceCount)

        // Team A advantage
        val adv = ScoringEngine.evaluate(
            config,
            pts(
                TeamSide.TEAM_A, TeamSide.TEAM_A, TeamSide.TEAM_A,
                TeamSide.TEAM_B, TeamSide.TEAM_B, TeamSide.TEAM_B,
                TeamSide.TEAM_A
            )
        )
        assertEquals("AD", adv.displayScoreA)

        // Back to 2nd deuce -> Golden Point!
        val d2 = ScoringEngine.evaluate(
            config,
            pts(
                TeamSide.TEAM_A, TeamSide.TEAM_A, TeamSide.TEAM_A,
                TeamSide.TEAM_B, TeamSide.TEAM_B, TeamSide.TEAM_B,
                TeamSide.TEAM_A, TeamSide.TEAM_B
            )
        )
        assertTrue(d2.isDecidingPoint)
        assertEquals("GP", d2.displayScoreA)

        // Next point wins game
        val won = ScoringEngine.evaluate(
            config,
            pts(
                TeamSide.TEAM_A, TeamSide.TEAM_A, TeamSide.TEAM_A,
                TeamSide.TEAM_B, TeamSide.TEAM_B, TeamSide.TEAM_B,
                TeamSide.TEAM_A, TeamSide.TEAM_B, TeamSide.TEAM_A
            )
        )
        assertEquals(1, won.currentGamesA)
        assertEquals(0, won.currentGamesB)
    }

    @Test
    fun starPoint_allowsTwoAdvantagesThenThirdDeuceIsDeciding() {
        val config = MatchConfig(
            matchMode = MatchMode.RACE_TO_GAMES,
            targetGames = 4,
            deuceRule = DeuceRule.STAR_POINT
        )
        val events = mutableListOf(
            TeamSide.TEAM_A, TeamSide.TEAM_A, TeamSide.TEAM_A,
            TeamSide.TEAM_B, TeamSide.TEAM_B, TeamSide.TEAM_B
        )
        assertFalse(ScoringEngine.evaluate(config, pts(*events.toTypedArray())).isDecidingPoint)
        events.addAll(listOf(TeamSide.TEAM_A, TeamSide.TEAM_B)) // 2nd deuce
        assertFalse(ScoringEngine.evaluate(config, pts(*events.toTypedArray())).isDecidingPoint)
        events.addAll(listOf(TeamSide.TEAM_A, TeamSide.TEAM_B)) // 3rd deuce -> Star Point!
        val star = ScoringEngine.evaluate(config, pts(*events.toTypedArray()))
        assertTrue(star.isDecidingPoint)
        assertEquals("★", star.displayScoreA)
    }

    @Test
    fun total4Games_endsInDrawWhenTiedAndAllowDraw() {
        val config = MatchConfig(
            matchMode = MatchMode.TOTAL_GAMES,
            targetGames = 4,
            totalGamesTieRule = TotalGamesTieRule.ALLOW_DRAW,
            deuceRule = DeuceRule.GOLDEN_POINT
        )
        val seq = buildList {
            repeat(4) { add(TeamSide.TEAM_A) } // 1-0
            repeat(4) { add(TeamSide.TEAM_B) } // 1-1
            repeat(4) { add(TeamSide.TEAM_A) } // 2-1
            repeat(4) { add(TeamSide.TEAM_B) } // 2-2 DRAW
        }
        val snap = ScoringEngine.evaluate(config, pts(*seq.toTypedArray()))
        assertTrue(snap.isMatchOver)
        assertTrue(snap.isDraw)
        assertNull(snap.winnerTeam)
        assertEquals("2-2 DRAW", snap.finalScoreSummary)
    }

    @Test
    fun raceTo7Points_uses1_2_2ServeRotationAndWinBy2() {
        val config = MatchConfig(
            matchMode = MatchMode.RACE_TO_POINTS,
            targetPoints = 7,
            pointsWinByTwo = true,
            pointsServeRule = PointsServeRule.TIEBREAK_1_THEN_2,
            initialServingTeam = TeamSide.TEAM_A
        )
        assertEquals(TeamSide.TEAM_A, ScoringEngine.evaluate(config, emptyList()).servingTeam)
        // After 1 point, server switches to B
        assertEquals(TeamSide.TEAM_B, ScoringEngine.evaluate(config, pts(TeamSide.TEAM_A)).servingTeam)
        // After 2 points, still B (serving 2nd of 2)
        assertEquals(TeamSide.TEAM_B, ScoringEngine.evaluate(config, pts(TeamSide.TEAM_A, TeamSide.TEAM_B)).servingTeam)
        // After 3 points, back to A
        assertEquals(TeamSide.TEAM_A, ScoringEngine.evaluate(config, pts(TeamSide.TEAM_A, TeamSide.TEAM_B, TeamSide.TEAM_A)).servingTeam)

        // 6-6 should not be over (win by 2)
        val sixAll = pts(
            TeamSide.TEAM_A, TeamSide.TEAM_B, TeamSide.TEAM_A, TeamSide.TEAM_B,
            TeamSide.TEAM_A, TeamSide.TEAM_B, TeamSide.TEAM_A, TeamSide.TEAM_B,
            TeamSide.TEAM_A, TeamSide.TEAM_B, TeamSide.TEAM_A, TeamSide.TEAM_B
        )
        assertFalse(ScoringEngine.evaluate(config, sixAll).isMatchOver)

        // 7-6 still not over
        val sevenSix = sixAll + pts(TeamSide.TEAM_A).map { it.copy(sequenceIndex = 12) }
        assertFalse(ScoringEngine.evaluate(config, sevenSix).isMatchOver)

        // 8-6 wins!
        val eightSix = sevenSix + pts(TeamSide.TEAM_A).map { it.copy(sequenceIndex = 13) }
        val fin = ScoringEngine.evaluate(config, eightSix)
        assertTrue(fin.isMatchOver)
        assertEquals(TeamSide.TEAM_A, fin.winnerTeam)
    }

    @Test
    fun totalPoints_decidingExtraPointWhenTied() {
        val config = MatchConfig(
            matchMode = MatchMode.TOTAL_POINTS,
            targetPoints = 4,
            totalPointsTieRule = TotalPointsTieRule.DECIDING_POINT,
            pointsServeRule = PointsServeRule.EVERY_2
        )
        val twoAll = pts(TeamSide.TEAM_A, TeamSide.TEAM_B, TeamSide.TEAM_A, TeamSide.TEAM_B)
        val mid = ScoringEngine.evaluate(config, twoAll)
        assertFalse(mid.isMatchOver)
        assertTrue(mid.isNextPointWins)

        val done = ScoringEngine.evaluate(config, twoAll + pts(TeamSide.TEAM_B).map { it.copy(sequenceIndex = 4) })
        assertTrue(done.isMatchOver)
        assertFalse(done.isDraw)
        assertEquals(TeamSide.TEAM_B, done.winnerTeam)
    }

    @Test
    fun raceTo4_triggersTiebreakAt3_3() {
        val config = MatchConfig(
            matchMode = MatchMode.RACE_TO_GAMES,
            targetGames = 4,
            raceToCapRule = RaceToCapRule.TIEBREAK_AT_MINUS_ONE,
            deuceRule = DeuceRule.GOLDEN_POINT
        )
        val seq = buildList {
            repeat(3) {
                repeat(4) { add(TeamSide.TEAM_A) }
                repeat(4) { add(TeamSide.TEAM_B) }
            }
        }
        val snap = ScoringEngine.evaluate(config, pts(*seq.toTypedArray()))
        assertEquals(3, snap.currentGamesA)
        assertEquals(3, snap.currentGamesB)
        assertTrue(snap.isInTiebreak)
    }
}
