package com.example

import com.example.data.local.EventFixtureEntity
import com.example.data.local.EventParticipantEntity
import com.example.data.local.MatchEntity
import com.example.engine.EloRatingEngine
import com.example.engine.RotationEngine
import com.example.engine.TournamentEngine
import com.example.model.EventStage
import com.example.model.EventType
import com.example.model.FixtureStatus
import com.example.model.MatchConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V2EnginesTest {

    private fun makeParticipant(id: Long, name: String, groupIndex: Int? = null, byes: Int = 0) =
        EventParticipantEntity(
            id = id,
            eventId = 1L,
            seed = id.toInt(),
            teamLabel = name,
            player1Name = name,
            groupIndex = groupIndex,
            byesCount = byes
        )

    @Test
    fun americanoIndividualPairsEightPlayersAcrossTwoCourts() {
        val players = (1L..8L).map { makeParticipant(it, "P$it") }
        val round1 = RotationEngine.generateIndividualRound(
            participants = players,
            existingFixtures = emptyList(),
            roundNumber = 1,
            courtsCount = 2,
            isMexicano = false,
            standings = emptyList(),
            seedShuffle = false
        )
        assertEquals(2, round1.fixtures.size)
        assertTrue(round1.restingParticipantIds.isEmpty())
        val assigned = round1.fixtures.flatMap { it.sideAIds + it.sideBIds }.toSet()
        assertEquals(8, assigned.size)
    }

    @Test
    fun americanoFairByeRotationChoosesPlayersWithFewestByes() {
        val players = listOf(
            makeParticipant(1, "P1", byes = 1),
            makeParticipant(2, "P2", byes = 1),
            makeParticipant(3, "P3", byes = 0),
            makeParticipant(4, "P4", byes = 0),
            makeParticipant(5, "P5", byes = 0)
        )
        val round = RotationEngine.generateIndividualRound(
            participants = players,
            existingFixtures = emptyList(),
            roundNumber = 2,
            courtsCount = 2,
            isMexicano = false,
            standings = emptyList(),
            seedShuffle = false
        )
        assertEquals(1, round.fixtures.size)
        assertEquals(1, round.restingParticipantIds.size)
        assertTrue(round.restingParticipantIds.first() in listOf(3L, 4L, 5L))
    }

    @Test
    fun mexicanoSeedsCourtOneAsOnePlusFourVsTwoPlusThree() {
        val players = (1L..4L).map { makeParticipant(it, "P$it") }
        val standings = listOf(
            com.example.model.StandingRow(1, 10L, "Top1", pointsFor = 40),
            com.example.model.StandingRow(2, 20L, "Top2", pointsFor = 30),
            com.example.model.StandingRow(3, 30L, "Top3", pointsFor = 20),
            com.example.model.StandingRow(4, 40L, "Top4", pointsFor = 10)
        )
        val customPlayers = listOf(10L, 20L, 30L, 40L).mapIndexed { i, id -> makeParticipant(id, "P${i + 1}") }
        val round = RotationEngine.generateIndividualRound(
            participants = customPlayers,
            existingFixtures = emptyList(),
            roundNumber = 2,
            courtsCount = 1,
            isMexicano = true,
            standings = standings,
            seedShuffle = false
        )
        assertEquals(1, round.fixtures.size)
        assertEquals(listOf(10L, 40L), round.fixtures[0].sideAIds)
        assertEquals(listOf(20L, 30L), round.fixtures[0].sideBIds)
        assertTrue(players.size == 4)
    }

    @Test
    fun leaderboardAppliesAverageByeCompensation() {
        val players = listOf(
            makeParticipant(1, "A", byes = 0),
            makeParticipant(2, "B", byes = 0),
            makeParticipant(3, "C", byes = 1)
        )
        val fixtures = listOf(
            EventFixtureEntity(
                id = 1L,
                eventId = 1L,
                stage = EventStage.ROUND.name,
                roundNumber = 1,
                courtNumber = 1,
                sideAParticipantIdsJson = "[1]",
                sideBParticipantIdsJson = "[2]",
                sideALabel = "A",
                sideBLabel = "B",
                scoreA = 16,
                scoreB = 8,
                winnerSide = "TEAM_A",
                status = FixtureStatus.COMPLETED.name
            )
        )
        val rows = RotationEngine.computeLeaderboard(EventType.AMERICANO_INDIVIDUAL, players, fixtures, byeCompensation = true)
        val rowC = rows.first { it.participantId == 3L }
        assertEquals(12, rowC.bonusComp)
        assertEquals(12, rowC.totalScore)
    }

    @Test
    fun roundRobinGeneratesCorrectFixtureCount() {
        val teams = (1L..4L).map { makeParticipant(it, "Team $it") }
        val fixtures = TournamentEngine.generateRoundRobinFixtures(1L, teams, courtsCount = 2)
        assertEquals(6, fixtures.size)
    }

    @Test
    fun knockoutDraftCreatesAutoByesForSixTeams() {
        val teams = (1L..6L).map { makeParticipant(it, "Seed $it") }
        val draft = TournamentEngine.buildKnockoutDraft(teams, courtsCount = 2, includeThirdPlace = true)
        val round1 = draft.filter { it.roundNumber == 1 }
        val autoByes = round1.filter { it.isAutoByeAdvance }
        assertEquals(4, round1.size)
        assertEquals(2, autoByes.size)
        assertTrue(draft.any { it.stage == EventStage.THIRD_PLACE })
    }

    @Test
    fun seedFromGroupsCrossSeedsA1WithB2() {
        val groupA = listOf(makeParticipant(1, "A1", 0), makeParticipant(2, "A2", 0))
        val groupB = listOf(makeParticipant(3, "B1", 1), makeParticipant(4, "B2", 1))
        val seeded = TournamentEngine.seedFromGroups(mapOf(0 to groupA, 1 to groupB), advancePerGroup = 2)
        val draft = TournamentEngine.buildKnockoutDraft(seeded, courtsCount = 2, includeThirdPlace = false)
        val round1 = draft.filter { it.roundNumber == 1 }
        assertEquals(2, round1.size)
        assertEquals(1L, round1[0].sideA?.id)
        assertEquals(4L, round1[0].sideB?.id)
        assertEquals(3L, round1[1].sideA?.id)
        assertEquals(2L, round1[1].sideB?.id)
    }

    @Test
    fun eloUpdateAndHeadToHeadPartnerSynergy() {
        val (newWin, newLose) = EloRatingEngine.calculateUpdate(1200, 1200, 1.0, isTournament = true)
        assertEquals(1216, newWin)
        assertEquals(1184, newLose)

        val matchOpp = MatchEntity(
            id = 1L, sport = "PADEL", status = "COMPLETED", configJson = "{}",
            teamAName = "A", teamBName = "B", winnerTeam = "TEAM_A", isDraw = false,
            finalScoreSummary = "6-4", formatBadge = "Race 6", totalPointsA = 32, totalPointsB = 26,
            durationSeconds = 1200L, createdAtMs = 0L, completedAtMs = 1L
        )
        val cfgOpp = MatchConfig(linkedPlayerA1Id = 1L, linkedPlayerB1Id = 2L)

        val matchPartner = matchOpp.copy(id = 2L, winnerTeam = "TEAM_A")
        val cfgPartner = MatchConfig(isDoubles = true, linkedPlayerA1Id = 1L, linkedPlayerA2Id = 2L, linkedPlayerB1Id = 3L, linkedPlayerB2Id = 4L)

        val h2h = EloRatingEngine.computeHeadToHead(1L, "Alex", 2L, "Ben", listOf(matchOpp to cfgOpp, matchPartner to cfgPartner))
        assertEquals(1, h2h.totalMatches)
        assertEquals(1, h2h.winsA)
        assertEquals(1, h2h.asPartnersMatches)
        assertEquals(1, h2h.asPartnersWins)
    }
}
