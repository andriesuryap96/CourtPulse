package com.example.data

import com.example.data.local.EventDao
import com.example.data.local.EventEntity
import com.example.data.local.EventFixtureEntity
import com.example.data.local.EventParticipantEntity
import com.example.engine.RotationEngine
import com.example.engine.TournamentEngine
import com.example.model.EventStage
import com.example.model.EventStatus
import com.example.model.EventType
import com.example.model.FixtureStatus
import com.example.model.Gender
import com.example.model.LiveCourtSummary
import com.example.model.LiveRoomSnapshot
import com.example.model.LiveStandingSummary
import com.example.model.MatchConfig
import com.example.model.PartnerMode
import com.example.model.Sport
import com.example.model.StandingRow
import com.example.model.TeamSide
import kotlinx.coroutines.flow.Flow

data class DraftParticipant(
    val teamLabel: String,
    val player1Name: String,
    val player2Name: String = "",
    val player1Id: Long? = null,
    val player2Id: Long? = null,
    val player1Gender: Gender = Gender.UNSPECIFIED,
    val player2Gender: Gender = Gender.UNSPECIFIED
)

class EventRepository(
    private val eventDao: EventDao,
    private val matchRepository: MatchRepository
) {
    val allEvents: Flow<List<EventEntity>> = eventDao.observeAllEvents()

    fun observeEvent(eventId: Long): Flow<EventEntity?> = eventDao.observeEventById(eventId)
    fun observeParticipants(eventId: Long): Flow<List<EventParticipantEntity>> = eventDao.observeParticipants(eventId)
    fun observeFixtures(eventId: Long): Flow<List<EventFixtureEntity>> = eventDao.observeFixtures(eventId)

    suspend fun getEvent(eventId: Long): EventEntity? = eventDao.getEventById(eventId)
    suspend fun getParticipants(eventId: Long): List<EventParticipantEntity> = eventDao.getParticipants(eventId)
    suspend fun getFixtures(eventId: Long): List<EventFixtureEntity> = eventDao.getFixtures(eventId)

    suspend fun deleteEvent(eventId: Long) = eventDao.deleteEventById(eventId)

    suspend fun createEvent(
        title: String,
        sport: Sport,
        eventType: EventType,
        partnerMode: PartnerMode,
        courtsCount: Int,
        groupCount: Int,
        advancePerGroup: Int,
        includeThirdPlace: Boolean,
        byeCompensation: Boolean,
        totalRounds: Int,
        fixtureConfig: MatchConfig,
        draftParticipants: List<DraftParticipant>
    ): Long {
        val cleanedConfig = fixtureConfig.copy(
            sport = sport,
            isDoubles = eventType.isIndividualRotation || partnerMode != PartnerMode.SINGLES,
            isMixedDoubles = partnerMode == PartnerMode.FIXED_MIXED_PARTNER
        )
        val eventId = eventDao.insertEvent(
            EventEntity(
                title = title.trim().ifBlank { "${eventType.shortLabel} Event" },
                sport = sport.name,
                eventType = eventType.name,
                partnerMode = partnerMode.name,
                courtsCount = courtsCount.coerceIn(1, 6),
                groupCount = groupCount.coerceIn(2, 4),
                advancePerGroup = advancePerGroup.coerceIn(1, 2),
                includeThirdPlace = includeThirdPlace,
                byeCompensation = byeCompensation,
                totalRounds = totalRounds.coerceIn(1, 15),
                currentRound = 1,
                fixtureConfigJson = matchRepository.encodeConfig(cleanedConfig),
                status = EventStatus.ACTIVE.name
            )
        )

        val participantEntities = draftParticipants.mapIndexed { idx, dp ->
            EventParticipantEntity(
                eventId = eventId,
                seed = idx + 1,
                teamLabel = dp.teamLabel.ifBlank {
                    if (dp.player2Name.isNotBlank()) "${dp.player1Name} / ${dp.player2Name}" else dp.player1Name
                },
                player1Id = dp.player1Id,
                player2Id = dp.player2Id,
                player1Name = dp.player1Name.ifBlank { "Player ${idx + 1}" },
                player2Name = dp.player2Name,
                player1Gender = dp.player1Gender.name,
                player2Gender = dp.player2Gender.name
            )
        }
        val insertedIds = eventDao.insertParticipants(participantEntities)
        val participantsWithIds = participantEntities.mapIndexed { i, e -> e.copy(id = insertedIds[i]) }

        when (eventType) {
            EventType.AMERICANO_INDIVIDUAL, EventType.MEXICANO_INDIVIDUAL -> {
                generateAndInsertSocialRound(
                    eventId = eventId,
                    eventType = eventType,
                    participants = participantsWithIds,
                    existingFixtures = emptyList(),
                    roundNumber = 1,
                    courtsCount = courtsCount,
                    standings = emptyList()
                )
            }
            EventType.AMERICANO_TEAM, EventType.MEXICANO_TEAM -> {
                generateAndInsertSocialRound(
                    eventId = eventId,
                    eventType = eventType,
                    participants = participantsWithIds,
                    existingFixtures = emptyList(),
                    roundNumber = 1,
                    courtsCount = courtsCount,
                    standings = emptyList()
                )
            }
            EventType.ROUND_ROBIN -> {
                val fixtures = TournamentEngine.generateRoundRobinFixtures(
                    eventId = eventId,
                    participants = participantsWithIds,
                    courtsCount = courtsCount,
                    stage = EventStage.ROUND
                )
                eventDao.insertFixtures(fixtures)
                val maxRound = fixtures.maxOfOrNull { it.roundNumber } ?: 1
                eventDao.getEventById(eventId)?.let { eventDao.updateEvent(it.copy(totalRounds = maxRound)) }
            }
            EventType.GROUPS_TO_KNOCKOUT -> {
                val grouped = TournamentEngine.assignGroups(participantsWithIds, groupCount)
                eventDao.updateParticipants(grouped)
                val groupMap = grouped.groupBy { it.groupIndex ?: 0 }
                val allFixtures = mutableListOf<EventFixtureEntity>()
                groupMap.entries.sortedBy { it.key }.forEach { (gIdx, members) ->
                    allFixtures.addAll(
                        TournamentEngine.generateRoundRobinFixtures(
                            eventId = eventId,
                            participants = members,
                            courtsCount = courtsCount,
                            stage = EventStage.GROUP,
                            groupIndex = gIdx
                        )
                    )
                }
                eventDao.insertFixtures(allFixtures)
                val maxRound = allFixtures.maxOfOrNull { it.roundNumber } ?: 1
                eventDao.getEventById(eventId)?.let { eventDao.updateEvent(it.copy(totalRounds = maxRound)) }
            }
            EventType.KNOCKOUT -> {
                insertKnockoutBracket(
                    eventId = eventId,
                    seededParticipants = participantsWithIds,
                    courtsCount = courtsCount,
                    includeThirdPlace = includeThirdPlace
                )
            }
        }
        return eventId
    }

    private suspend fun generateAndInsertSocialRound(
        eventId: Long,
        eventType: EventType,
        participants: List<EventParticipantEntity>,
        existingFixtures: List<EventFixtureEntity>,
        roundNumber: Int,
        courtsCount: Int,
        standings: List<StandingRow>
    ) {
        val round = if (eventType.isIndividualRotation) {
            RotationEngine.generateIndividualRound(
                participants = participants,
                existingFixtures = existingFixtures,
                roundNumber = roundNumber,
                courtsCount = courtsCount,
                isMexicano = eventType == EventType.MEXICANO_INDIVIDUAL,
                standings = standings,
                seedShuffle = roundNumber == 1
            )
        } else {
            RotationEngine.generateTeamRound(
                teams = participants,
                existingFixtures = existingFixtures,
                roundNumber = roundNumber,
                courtsCount = courtsCount,
                isMexicano = eventType == EventType.MEXICANO_TEAM,
                standings = standings
            )
        }

        val fixtureEntities = round.fixtures.map { p ->
            EventFixtureEntity(
                eventId = eventId,
                stage = EventStage.ROUND.name,
                roundNumber = roundNumber,
                courtNumber = p.courtNumber,
                sideAParticipantIdsJson = RotationEngine.encodeIdList(p.sideAIds),
                sideBParticipantIdsJson = RotationEngine.encodeIdList(p.sideBIds),
                sideALabel = p.sideALabel,
                sideBLabel = p.sideBLabel,
                status = FixtureStatus.PENDING.name
            )
        }
        eventDao.insertFixtures(fixtureEntities)

        if (round.restingParticipantIds.isNotEmpty()) {
            val restSet = round.restingParticipantIds.toSet()
            val updated = participants.filter { it.id in restSet }.map { it.copy(byesCount = it.byesCount + 1) }
            eventDao.updateParticipants(updated)
        }
    }

    suspend fun generateNextRound(eventId: Long): Boolean {
        val event = eventDao.getEventById(eventId) ?: return false
        val eventType = runCatching { EventType.valueOf(event.eventType) }.getOrNull() ?: return false
        if (!eventType.isSocialRotation) return false

        val participants = eventDao.getParticipants(eventId)
        val existingFixtures = eventDao.getFixtures(eventId)
        val standings = RotationEngine.computeLeaderboard(eventType, participants, existingFixtures, event.byeCompensation)
        val nextRound = event.currentRound + 1

        generateAndInsertSocialRound(
            eventId = eventId,
            eventType = eventType,
            participants = participants,
            existingFixtures = existingFixtures,
            roundNumber = nextRound,
            courtsCount = event.courtsCount,
            standings = standings
        )
        eventDao.updateEvent(
            event.copy(
                currentRound = nextRound,
                totalRounds = maxOf(event.totalRounds, nextRound),
                updatedAtMs = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun lockGroupsAndSeedKnockout(eventId: Long): Boolean {
        val event = eventDao.getEventById(eventId) ?: return false
        val participants = eventDao.getParticipants(eventId)
        val fixtures = eventDao.getFixtures(eventId).filter { it.stage == EventStage.GROUP.name }
        val eventType = runCatching { EventType.valueOf(event.eventType) }.getOrDefault(EventType.GROUPS_TO_KNOCKOUT)

        val participantMap = participants.associateBy { it.id }
        val groupStandings = participants.groupBy { it.groupIndex ?: 0 }.mapValues { (_, members) ->
            RotationEngine.computeLeaderboard(eventType, members, fixtures, false)
                .mapNotNull { row -> participantMap[row.participantId] }
        }
        val seeded = TournamentEngine.seedFromGroups(groupStandings, event.advancePerGroup)
        if (seeded.size < 2) return false

        eventDao.deleteKnockoutFixtures(eventId)
        insertKnockoutBracket(
            eventId = eventId,
            seededParticipants = seeded,
            courtsCount = event.courtsCount,
            includeThirdPlace = event.includeThirdPlace
        )
        eventDao.updateEvent(event.copy(updatedAtMs = System.currentTimeMillis()))
        return true
    }

    private suspend fun insertKnockoutBracket(
        eventId: Long,
        seededParticipants: List<EventParticipantEntity>,
        courtsCount: Int,
        includeThirdPlace: Boolean
    ) {
        val drafts = TournamentEngine.buildKnockoutDraft(seededParticipants, courtsCount, includeThirdPlace)
        // Insert from highest round downward so nextFixtureId resolves cleanly
        val keyToId = mutableMapOf<String, Long>()
        val maxRound = drafts.maxOfOrNull { it.roundNumber } ?: 1
        val sfTargets = mutableListOf<EventFixtureEntity>()

        for (r in maxRound downTo 1) {
            val layer = drafts.filter { it.roundNumber == r }
            for (node in layer) {
                val nextId = node.nextTempKey?.let { keyToId[it] }
                val autoWinner = when {
                    node.isAutoByeAdvance && node.sideA != null -> TeamSide.TEAM_A.name
                    node.isAutoByeAdvance && node.sideB != null -> TeamSide.TEAM_B.name
                    else -> null
                }
                val entity = EventFixtureEntity(
                    eventId = eventId,
                    stage = node.stage.name,
                    roundNumber = node.roundNumber,
                    courtNumber = node.courtNumber,
                    bracketSlot = node.bracketSlot,
                    nextFixtureId = nextId,
                    nextSlotIsTeamA = node.nextSlotIsTeamA,
                    sideAParticipantIdsJson = node.sideA?.let { RotationEngine.encodeIdList(listOf(it.id)) } ?: "[]",
                    sideBParticipantIdsJson = node.sideB?.let { RotationEngine.encodeIdList(listOf(it.id)) } ?: "[]",
                    sideALabel = node.sideA?.teamLabel ?: if (node.roundNumber == 1) "BYE" else "TBD",
                    sideBLabel = node.sideB?.teamLabel ?: if (node.roundNumber == 1) "BYE" else "TBD",
                    winnerSide = autoWinner,
                    status = if (node.isAutoByeAdvance) FixtureStatus.COMPLETED.name else FixtureStatus.PENDING.name
                )
                val insertedId = eventDao.insertFixture(entity)
                keyToId[node.tempKey] = insertedId
                if (node.isAutoByeAdvance && nextId != null && autoWinner != null) {
                    val adv = if (autoWinner == TeamSide.TEAM_A.name) node.sideA else node.sideB
                    if (adv != null) {
                        advanceParticipantToFixture(nextId, node.nextSlotIsTeamA, adv.id, adv.teamLabel)
                    }
                }
                if (node.stage == EventStage.SF) sfTargets.add(entity.copy(id = insertedId))
            }
        }
    }

    private suspend fun advanceParticipantToFixture(
        targetFixtureId: Long,
        toTeamA: Boolean,
        participantId: Long,
        label: String
    ) {
        val target = eventDao.getFixtureById(targetFixtureId) ?: return
        val idsJson = RotationEngine.encodeIdList(listOf(participantId))
        val updated = if (toTeamA) {
            target.copy(sideAParticipantIdsJson = idsJson, sideALabel = label)
        } else {
            target.copy(sideBParticipantIdsJson = idsJson, sideBLabel = label)
        }
        eventDao.updateFixture(updated)
    }

    suspend fun recordFixtureResult(
        fixtureId: Long,
        scoreA: Int,
        scoreB: Int,
        linkedMatchId: Long? = null
    ) {
        val fix = eventDao.getFixtureById(fixtureId) ?: return
        val isDraw = scoreA == scoreB
        val winnerSide = when {
            isDraw -> null
            scoreA > scoreB -> TeamSide.TEAM_A.name
            else -> TeamSide.TEAM_B.name
        }
        val updated = fix.copy(
            scoreA = scoreA,
            scoreB = scoreB,
            winnerSide = winnerSide,
            isDraw = isDraw,
            linkedMatchId = linkedMatchId ?: fix.linkedMatchId,
            status = FixtureStatus.COMPLETED.name
        )
        eventDao.updateFixture(updated)

        // Auto-advance knockout winner
        if (!isDraw && winnerSide != null && fix.nextFixtureId != null) {
            val winnerIds = if (winnerSide == TeamSide.TEAM_A.name) {
                RotationEngine.parseIdList(fix.sideAParticipantIdsJson)
            } else {
                RotationEngine.parseIdList(fix.sideBParticipantIdsJson)
            }
            val winnerLabel = if (winnerSide == TeamSide.TEAM_A.name) fix.sideALabel else fix.sideBLabel
            val wId = winnerIds.firstOrNull()
            if (wId != null) {
                advanceParticipantToFixture(fix.nextFixtureId, fix.nextSlotIsTeamA, wId, winnerLabel)
            }
        }

        // Auto-place semifinal loser in 3rd place playoff if present
        if (!isDraw && winnerSide != null && fix.stage == EventStage.SF.name) {
            val third = eventDao.getFixtures(fix.eventId).find { it.stage == EventStage.THIRD_PLACE.name }
            if (third != null) {
                val loserIds = if (winnerSide == TeamSide.TEAM_A.name) {
                    RotationEngine.parseIdList(fix.sideBParticipantIdsJson)
                } else {
                    RotationEngine.parseIdList(fix.sideAParticipantIdsJson)
                }
                val loserLabel = if (winnerSide == TeamSide.TEAM_A.name) fix.sideBLabel else fix.sideALabel
                val lId = loserIds.firstOrNull()
                if (lId != null) {
                    advanceParticipantToFixture(third.id, fix.bracketSlot == 0, lId, loserLabel)
                }
            }
        }

        eventDao.getEventById(fix.eventId)?.let { event ->
            val allFixes = eventDao.getFixtures(fix.eventId)
            val finalFix = allFixes.find { it.stage == EventStage.FINAL.name }
            val completedAll = when {
                finalFix != null && finalFix.status == FixtureStatus.COMPLETED.name -> true
                event.eventType == EventType.ROUND_ROBIN.name && allFixes.isNotEmpty() && allFixes.all { it.status == FixtureStatus.COMPLETED.name } -> true
                else -> false
            }
            eventDao.updateEvent(
                event.copy(
                    status = if (completedAll) EventStatus.COMPLETED.name else EventStatus.ACTIVE.name,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun launchLiveMatchForFixture(fixtureId: Long): Long? {
        val fix = eventDao.getFixtureById(fixtureId) ?: return null
        if (fix.linkedMatchId != null) return fix.linkedMatchId

        val event = eventDao.getEventById(fix.eventId) ?: return null
        val participants = eventDao.getParticipants(fix.eventId).associateBy { it.id }
        val baseConfig = matchRepository.decodeConfig(event.fixtureConfigJson)

        val aIds = RotationEngine.parseIdList(fix.sideAParticipantIdsJson)
        val bIds = RotationEngine.parseIdList(fix.sideBParticipantIdsJson)
        val aP1 = aIds.getOrNull(0)?.let { participants[it] }
        val aP2 = aIds.getOrNull(1)?.let { participants[it] }
        val bP1 = bIds.getOrNull(0)?.let { participants[it] }
        val bP2 = bIds.getOrNull(1)?.let { participants[it] }

        val matchConfig = baseConfig.copy(
            teamAName = fix.sideALabel,
            teamBName = fix.sideBLabel,
            teamAPlayer1 = aP1?.player1Name ?: fix.sideALabel,
            teamAPlayer2 = aP2?.player1Name ?: aP1?.player2Name.orEmpty(),
            teamBPlayer1 = bP1?.player1Name ?: fix.sideBLabel,
            teamBPlayer2 = bP2?.player1Name ?: bP1?.player2Name.orEmpty(),
            teamAPlayer1Gender = aP1?.player1Gender ?: "UNSPECIFIED",
            teamAPlayer2Gender = aP2?.player1Gender ?: aP1?.player2Gender ?: "UNSPECIFIED",
            teamBPlayer1Gender = bP1?.player1Gender ?: "UNSPECIFIED",
            teamBPlayer2Gender = bP2?.player1Gender ?: bP1?.player2Gender ?: "UNSPECIFIED",
            linkedPlayerA1Id = aP1?.player1Id,
            linkedPlayerA2Id = aP2?.player1Id ?: aP1?.player2Id,
            linkedPlayerB1Id = bP1?.player1Id,
            linkedPlayerB2Id = bP2?.player1Id ?: bP1?.player2Id,
            eventFixtureId = fixtureId,
            liveRoomCode = event.roomCode
        )

        val matchId = matchRepository.createMatch(matchConfig)
        eventDao.updateFixture(fix.copy(linkedMatchId = matchId, status = FixtureStatus.LIVE.name))
        return matchId
    }

    suspend fun setEventRoomCode(eventId: Long, roomCode: String) {
        val event = eventDao.getEventById(eventId) ?: return
        eventDao.updateEvent(event.copy(roomCode = roomCode, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun buildLiveRoomSnapshot(eventId: Long): LiveRoomSnapshot? {
        val event = eventDao.getEventById(eventId) ?: return null
        val code = event.roomCode ?: return null
        val participants = eventDao.getParticipants(eventId)
        val fixtures = eventDao.getFixtures(eventId)
        val eventType = runCatching { EventType.valueOf(event.eventType) }.getOrDefault(EventType.AMERICANO_INDIVIDUAL)
        val partnerMode = runCatching { PartnerMode.valueOf(event.partnerMode) }.getOrDefault(PartnerMode.FIXED_PARTNER)
        val standings = RotationEngine.computeLeaderboard(eventType, participants, fixtures, event.byeCompensation)

        val courtSummaries = fixtures.filter { it.stage == EventStage.ROUND.name || it.stage == EventStage.GROUP.name }.map { f ->
            LiveCourtSummary(
                label = if (f.groupIndex != null) TournamentEngine.groupName(f.groupIndex) else "Round ${f.roundNumber} · C${f.courtNumber}",
                stage = f.stage,
                roundNumber = f.roundNumber,
                courtNumber = f.courtNumber,
                sideA = f.sideALabel,
                sideB = f.sideBLabel,
                scoreA = f.scoreA?.toString() ?: "-",
                scoreB = f.scoreB?.toString() ?: "-",
                status = f.status,
                winnerSide = f.winnerSide
            )
        }
        val bracketSummaries = fixtures.filter { it.stage in listOf("QF", "SF", "FINAL", "THIRD_PLACE") }.map { f ->
            LiveCourtSummary(
                label = EventStage.valueOf(f.stage).label,
                stage = f.stage,
                roundNumber = f.roundNumber,
                courtNumber = f.courtNumber,
                sideA = f.sideALabel,
                sideB = f.sideBLabel,
                scoreA = f.scoreA?.toString() ?: "-",
                scoreB = f.scoreB?.toString() ?: "-",
                status = f.status,
                winnerSide = f.winnerSide
            )
        }
        val standingSummaries = standings.map { row ->
            LiveStandingSummary(
                rank = row.rank,
                name = row.label,
                groupName = row.groupIndex?.let { TournamentEngine.groupName(it) },
                played = row.played,
                wins = row.wins,
                draws = row.draws,
                losses = row.losses,
                diff = row.diff,
                score = if (eventType.isSocialRotation) row.totalScore else row.tablePoints
            )
        }

        return LiveRoomSnapshot(
            roomCode = code,
            roomType = "EVENT",
            title = event.title,
            subtitle = eventType.label,
            sport = event.sport,
            partnerMode = partnerMode.shortLabel,
            status = if (event.status == EventStatus.COMPLETED.name) "COMPLETED" else "LIVE",
            updatedAtMs = System.currentTimeMillis(),
            courts = courtSummaries,
            standings = standingSummaries,
            brackets = bracketSummaries
        )
    }

    suspend fun completeSocialEvent(eventId: Long) {
        val event = eventDao.getEventById(eventId) ?: return
        eventDao.updateEvent(event.copy(status = EventStatus.COMPLETED.name, updatedAtMs = System.currentTimeMillis()))
    }
}
