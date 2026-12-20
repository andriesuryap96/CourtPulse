package com.example.engine

import com.example.data.local.EventFixtureEntity
import com.example.data.local.EventParticipantEntity
import com.example.model.EventStage
import com.example.model.FixtureStatus
import com.example.model.TeamSide

object TournamentEngine {

    /**
     * Generates a full Round Robin fixture list using the Circle Method.
     */
    fun generateRoundRobinFixtures(
        eventId: Long,
        participants: List<EventParticipantEntity>,
        courtsCount: Int,
        stage: EventStage = EventStage.ROUND,
        groupIndex: Int? = null
    ): List<EventFixtureEntity> {
        if (participants.size < 2) return emptyList()
        val list: MutableList<EventParticipantEntity?> = participants.sortedBy { it.seed }.toMutableList()
        if (list.size % 2 == 1) list.add(null) // BYE slot

        val n = list.size
        val numRounds = n - 1
        val fixtures = mutableListOf<EventFixtureEntity>()
        val rotating = list.toMutableList()

        for (r in 0 until numRounds) {
            var court = 1
            for (i in 0 until n / 2) {
                val pA = rotating[i]
                val pB = rotating[n - 1 - i]
                if (pA != null && pB != null) {
                    fixtures.add(
                        EventFixtureEntity(
                            eventId = eventId,
                            stage = stage.name,
                            roundNumber = r + 1,
                            courtNumber = ((court - 1) % courtsCount.coerceAtLeast(1)) + 1,
                            groupIndex = groupIndex,
                            bracketSlot = court - 1,
                            sideAParticipantIdsJson = RotationEngine.encodeIdList(listOf(pA.id)),
                            sideBParticipantIdsJson = RotationEngine.encodeIdList(listOf(pB.id)),
                            sideALabel = pA.teamLabel,
                            sideBLabel = pB.teamLabel,
                            status = FixtureStatus.PENDING.name
                        )
                    )
                    court++
                }
            }
            // Rotate all except index 0
            val last = rotating.removeAt(rotating.size - 1)
            rotating.add(1, last)
        }
        return fixtures
    }

    /**
     * Snake-seeds participants into balanced groups (e.g., 2 or 4 groups).
     */
    fun assignGroups(
        participants: List<EventParticipantEntity>,
        groupCount: Int
    ): List<EventParticipantEntity> {
        val gCount = groupCount.coerceIn(2, 4)
        return participants.sortedBy { it.seed }.mapIndexed { idx, p ->
            val row = idx / gCount
            val col = idx % gCount
            val groupIdx = if (row % 2 == 0) col else (gCount - 1 - col)
            p.copy(groupIndex = groupIdx)
        }
    }

    /**
     * Builds Single Elimination bracket rounds (returns draft list with temporary round/slot indices).
     * Callers insert from final round backward so `nextFixtureId` links directly to real DB IDs!
     */
    data class DraftBracketNode(
        val tempKey: String,
        val stage: EventStage,
        val roundNumber: Int,
        val courtNumber: Int,
        val bracketSlot: Int,
        val nextTempKey: String?,
        val nextSlotIsTeamA: Boolean,
        val sideA: EventParticipantEntity?,
        val sideB: EventParticipantEntity?,
        val isAutoByeAdvance: Boolean
    )

    fun buildKnockoutDraft(
        seededParticipants: List<EventParticipantEntity>,
        courtsCount: Int,
        includeThirdPlace: Boolean
    ): List<DraftBracketNode> {
        val count = seededParticipants.size
        if (count < 2) return emptyList()

        val bracketSize = when {
            count <= 2 -> 2
            count <= 4 -> 4
            count <= 8 -> 8
            else -> 16
        }

        val order = standardBracketSeedOrder(bracketSize)
        val slots = order.map { seedOneBased -> seededParticipants.getOrNull(seedOneBased - 1) }

        val totalRounds = Integer.numberOfTrailingZeros(bracketSize)
        val nodes = mutableListOf<DraftBracketNode>()

        fun stageForRemainingMatches(matchesInRound: Int): EventStage = when (matchesInRound) {
            1 -> EventStage.FINAL
            2 -> EventStage.SF
            4 -> EventStage.QF
            else -> EventStage.ROUND
        }

        // Round 1 (leaf matches)
        val r1Matches = bracketSize / 2
        val r1Stage = stageForRemainingMatches(r1Matches)
        for (i in 0 until r1Matches) {
            val a = slots[i * 2]
            val b = slots[i * 2 + 1]
            val nextKey = if (r1Matches > 1) "R2_$i".let { "R2_${i / 2}" } else null
            nodes.add(
                DraftBracketNode(
                    tempKey = "R1_$i",
                    stage = r1Stage,
                    roundNumber = 1,
                    courtNumber = (i % courtsCount.coerceAtLeast(1)) + 1,
                    bracketSlot = i,
                    nextTempKey = nextKey,
                    nextSlotIsTeamA = i % 2 == 0,
                    sideA = a,
                    sideB = b,
                    isAutoByeAdvance = (a != null && b == null) || (a == null && b != null)
                )
            )
        }

        // Subsequent rounds up to Final
        var matchesInRound = r1Matches / 2
        var rNum = 2
        while (matchesInRound >= 1) {
            val stage = stageForRemainingMatches(matchesInRound)
            for (i in 0 until matchesInRound) {
                val nextKey = if (matchesInRound > 1) "R${rNum + 1}_${i / 2}" else null
                nodes.add(
                    DraftBracketNode(
                        tempKey = "R${rNum}_$i",
                        stage = stage,
                        roundNumber = rNum,
                        courtNumber = (i % courtsCount.coerceAtLeast(1)) + 1,
                        bracketSlot = i,
                        nextTempKey = nextKey,
                        nextSlotIsTeamA = i % 2 == 0,
                        sideA = null,
                        sideB = null,
                        isAutoByeAdvance = false
                    )
                )
            }
            matchesInRound /= 2
            rNum++
        }

        if (includeThirdPlace && bracketSize >= 4) {
            nodes.add(
                DraftBracketNode(
                    tempKey = "THIRD_PLACE",
                    stage = EventStage.THIRD_PLACE,
                    roundNumber = totalRounds,
                    courtNumber = 2.coerceAtMost(courtsCount.coerceAtLeast(1)),
                    bracketSlot = 1,
                    nextTempKey = null,
                    nextSlotIsTeamA = true,
                    sideA = null,
                    sideB = null,
                    isAutoByeAdvance = false
                )
            )
        }

        return nodes
    }

    /**
     * Cross-seeds group finishers for knockout: A1 vs B2, B1 vs A2, C1 vs D2, D1 vs C2.
     */
    fun seedFromGroups(
        groupStandings: Map<Int, List<EventParticipantEntity>>,
        advancePerGroup: Int
    ): List<EventParticipantEntity> {
        val groupKeys = groupStandings.keys.sorted()
        if (advancePerGroup == 1) {
            return groupKeys.mapNotNull { groupStandings[it]?.firstOrNull() }
        }
        val winners = groupKeys.mapNotNull { groupStandings[it]?.getOrNull(0) }
        val runnersUp = groupKeys.mapNotNull { groupStandings[it]?.getOrNull(1) }
        val result = mutableListOf<EventParticipantEntity>()
        // Match standardBracketSeedOrder so same-group teams land on opposite bracket halves:
        // 4-team order [1,4,2,3] -> [A1, B1, A2, B2] => (A1 vs B2) and (B1 vs A2)
        // 8-team order [1,8,4,5,2,7,3,6] -> [A1, B1, C1, D1, C2, D2, A2, B2]
        //   => (A1 vs B2), (D1 vs C2), (B1 vs A2), (C1 vs D2)
        if (winners.size == 2 && runnersUp.size == 2) {
            result.addAll(listOf(winners[0], winners[1], runnersUp[0], runnersUp[1]))
        } else if (winners.size == 4 && runnersUp.size == 4) {
            result.addAll(
                listOf(
                    winners[0], winners[1], winners[2], winners[3],
                    runnersUp[2], runnersUp[3], runnersUp[0], runnersUp[1]
                )
            )
        } else {
            result.addAll(winners)
            result.addAll(runnersUp.reversed())
        }
        return result
    }

    private fun standardBracketSeedOrder(size: Int): List<Int> {
        var seeds = listOf(1, 2)
        while (seeds.size < size) {
            val sum = seeds.size * 2 + 1
            val next = mutableListOf<Int>()
            for (s in seeds) {
                next.add(s)
                next.add(sum - s)
            }
            seeds = next
        }
        return seeds
    }

    fun groupName(index: Int): String = "Group ${('A' + index)}"
}
