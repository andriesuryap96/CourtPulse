package com.example.engine

import com.example.data.local.EventFixtureEntity
import com.example.data.local.EventParticipantEntity
import com.example.model.EventStage
import com.example.model.EventType
import com.example.model.FixtureStatus
import com.example.model.StandingRow
import com.example.model.TeamSide
import kotlin.math.roundToInt

data class GeneratedRound(
    val roundNumber: Int,
    val fixtures: List<GeneratedPairing>,
    val restingParticipantIds: List<Long>
)

data class GeneratedPairing(
    val courtNumber: Int,
    val sideAIds: List<Long>,
    val sideBIds: List<Long>,
    val sideALabel: String,
    val sideBLabel: String
)

object RotationEngine {

    private fun pairKey(a: Long, b: Long): Pair<Long, Long> = if (a < b) a to b else b to a

    fun generateIndividualRound(
        participants: List<EventParticipantEntity>,
        existingFixtures: List<EventFixtureEntity>,
        roundNumber: Int,
        courtsCount: Int,
        isMexicano: Boolean,
        standings: List<StandingRow>,
        seedShuffle: Boolean = false
    ): GeneratedRound {
        if (participants.size < 4) {
            return GeneratedRound(roundNumber, emptyList(), participants.map { it.id })
        }

        val maxPlaying = minOf(courtsCount * 4, (participants.size / 4) * 4)
        val numResting = participants.size - maxPlaying

        val byeCounts = mutableMapOf<Long, Int>()
        val partnerCounts = mutableMapOf<Pair<Long, Long>, Int>()
        val opponentCounts = mutableMapOf<Pair<Long, Long>, Int>()
        val participantMap = participants.associateBy { it.id }

        participants.forEach { byeCounts[it.id] = it.byesCount }

        existingFixtures.forEach { fix ->
            val aIds = parseIdList(fix.sideAParticipantIdsJson)
            val bIds = parseIdList(fix.sideBParticipantIdsJson)
            if (aIds.size == 2) {
                val k = pairKey(aIds[0], aIds[1])
                partnerCounts[k] = (partnerCounts[k] ?: 0) + 1
            }
            if (bIds.size == 2) {
                val k = pairKey(bIds[0], bIds[1])
                partnerCounts[k] = (partnerCounts[k] ?: 0) + 1
            }
            for (a in aIds) {
                for (b in bIds) {
                    val k = pairKey(a, b)
                    opponentCounts[k] = (opponentCounts[k] ?: 0) + 1
                }
            }
        }

        // Order candidates for picking who rests (fewest byes first; tiebreak lowest score/seed)
        val rankMap = standings.associate { it.participantId to it.rank }
        val restingCandidates = if (isMexicano && roundNumber > 1) {
            participants.sortedWith(
                compareBy<EventParticipantEntity> { byeCounts[it.id] ?: 0 }
                    .thenByDescending { rankMap[it.id] ?: Int.MAX_VALUE }
                    .thenByDescending { it.seed }
            )
        } else {
            participants.sortedWith(
                compareBy<EventParticipantEntity> { byeCounts[it.id] ?: 0 }
                    .thenBy { (it.seed + roundNumber * 3) % participants.size }
            )
        }

        val resting = restingCandidates.take(numResting)
        val restingIds = resting.map { it.id }.toSet()
        val activePool = participants.filterNot { it.id in restingIds }

        val pairings = mutableListOf<GeneratedPairing>()

        if (isMexicano) {
            // Classic Mexicano: rank active pool by live leaderboard -> chunk into courts of 4 -> pair 1+4 vs 2+3
            val orderedActive = if (roundNumber == 1) {
                if (seedShuffle) activePool.shuffled() else activePool.sortedBy { it.seed }
            } else {
                activePool.sortedBy { rankMap[it.id] ?: Int.MAX_VALUE }
            }
            orderedActive.chunked(4).forEachIndexed { idx, quad ->
                if (quad.size == 4) {
                    val p1 = quad[0]; val p2 = quad[1]; val p3 = quad[2]; val p4 = quad[3]
                    val labelA = "${p1.player1Name} / ${p4.player1Name}"
                    val labelB = "${p2.player1Name} / ${p3.player1Name}"
                    pairings.add(
                        GeneratedPairing(
                            courtNumber = idx + 1,
                            sideAIds = listOf(p1.id, p4.id),
                            sideBIds = listOf(p2.id, p3.id),
                            sideALabel = labelA,
                            sideBLabel = labelB
                        )
                    )
                }
            }
        } else {
            // Americano: greedy pairing minimizing repeated partners first, then repeated opponents
            val remaining = activePool.toMutableList()
            // Rotate start order by roundNumber so different seeds anchor different courts
            if (remaining.size > 1) {
                val shift = ((roundNumber - 1) * 2) % remaining.size
                val rotated = remaining.drop(shift) + remaining.take(shift)
                remaining.clear()
                remaining.addAll(rotated)
            }

            var court = 1
            while (remaining.size >= 4) {
                val first = remaining.removeAt(0)
                // Choose best partner for first
                val partner = remaining.minByOrNull { cand ->
                    (partnerCounts[pairKey(first.id, cand.id)] ?: 0) * 100 +
                        (opponentCounts[pairKey(first.id, cand.id)] ?: 0)
                } ?: break
                remaining.remove(partner)

                // Pick best opposing pair minimizing opponent & partner repetition
                var bestPair: Pair<EventParticipantEntity, EventParticipantEntity>? = null
                var bestCost = Int.MAX_VALUE
                for (i in 0 until remaining.size) {
                    for (j in i + 1 until remaining.size) {
                        val c1 = remaining[i]
                        val c2 = remaining[j]
                        val cost =
                            (partnerCounts[pairKey(c1.id, c2.id)] ?: 0) * 100 +
                                (opponentCounts[pairKey(first.id, c1.id)] ?: 0) * 12 +
                                (opponentCounts[pairKey(first.id, c2.id)] ?: 0) * 12 +
                                (opponentCounts[pairKey(partner.id, c1.id)] ?: 0) * 12 +
                                (opponentCounts[pairKey(partner.id, c2.id)] ?: 0) * 12
                        if (cost < bestCost) {
                            bestCost = cost
                            bestPair = c1 to c2
                        }
                    }
                }
                val opp = bestPair ?: break
                remaining.remove(opp.first)
                remaining.remove(opp.second)

                val pA1 = participantMap[first.id] ?: first
                val pA2 = participantMap[partner.id] ?: partner
                pairings.add(
                    GeneratedPairing(
                        courtNumber = court++,
                        sideAIds = listOf(pA1.id, pA2.id),
                        sideBIds = listOf(opp.first.id, opp.second.id),
                        sideALabel = "${pA1.player1Name} / ${pA2.player1Name}",
                        sideBLabel = "${opp.first.player1Name} / ${opp.second.player1Name}"
                    )
                )
            }
        }

        return GeneratedRound(
            roundNumber = roundNumber,
            fixtures = pairings,
            restingParticipantIds = resting.map { it.id }
        )
    }

    fun generateTeamRound(
        teams: List<EventParticipantEntity>,
        existingFixtures: List<EventFixtureEntity>,
        roundNumber: Int,
        courtsCount: Int,
        isMexicano: Boolean,
        standings: List<StandingRow>
    ): GeneratedRound {
        if (teams.size < 2) return GeneratedRound(roundNumber, emptyList(), teams.map { it.id })

        val maxPlaying = minOf(courtsCount * 2, (teams.size / 2) * 2)
        val numResting = teams.size - maxPlaying
        val rankMap = standings.associate { it.participantId to it.rank }

        val playedOpponents = mutableMapOf<Pair<Long, Long>, Int>()
        existingFixtures.forEach { fix ->
            val a = parseIdList(fix.sideAParticipantIdsJson).firstOrNull()
            val b = parseIdList(fix.sideBParticipantIdsJson).firstOrNull()
            if (a != null && b != null) {
                val k = pairKey(a, b)
                playedOpponents[k] = (playedOpponents[k] ?: 0) + 1
            }
        }

        val sortedForRest = if (isMexicano && roundNumber > 1) {
            teams.sortedWith(
                compareBy<EventParticipantEntity> { it.byesCount }
                    .thenByDescending { rankMap[it.id] ?: Int.MAX_VALUE }
            )
        } else {
            teams.sortedWith(
                compareBy<EventParticipantEntity> { it.byesCount }
                    .thenBy { (it.seed + roundNumber) % teams.size }
            )
        }
        val resting = sortedForRest.take(numResting)
        val restIds = resting.map { it.id }.toSet()
        val active = teams.filterNot { it.id in restIds }.let { pool ->
            if (isMexicano && roundNumber > 1) pool.sortedBy { rankMap[it.id] ?: Int.MAX_VALUE }
            else pool.sortedBy { it.seed }
        }.toMutableList()

        val pairings = mutableListOf<GeneratedPairing>()
        var court = 1
        while (active.size >= 2) {
            val a = active.removeAt(0)
            val b = if (isMexicano && roundNumber > 1) {
                active.removeAt(0)
            } else {
                val opp = active.minByOrNull { playedOpponents[pairKey(a.id, it.id)] ?: 0 } ?: active.first()
                active.remove(opp)
                opp
            }
            pairings.add(
                GeneratedPairing(
                    courtNumber = court++,
                    sideAIds = listOf(a.id),
                    sideBIds = listOf(b.id),
                    sideALabel = a.teamLabel,
                    sideBLabel = b.teamLabel
                )
            )
        }

        return GeneratedRound(roundNumber, pairings, resting.map { it.id })
    }

    fun computeLeaderboard(
        eventType: EventType,
        participants: List<EventParticipantEntity>,
        fixtures: List<EventFixtureEntity>,
        byeCompensation: Boolean
    ): List<StandingRow> {
        data class Acc(
            var played: Int = 0,
            var wins: Int = 0,
            var draws: Int = 0,
            var losses: Int = 0,
            var ptsFor: Int = 0,
            var ptsAgainst: Int = 0,
            var tablePts: Int = 0
        )

        val map = participants.associate { it.id to Acc() }
        fixtures.filter { it.status == FixtureStatus.COMPLETED.name }.forEach { fix ->
            val sA = fix.scoreA ?: 0
            val sB = fix.scoreB ?: 0
            val aIds = parseIdList(fix.sideAParticipantIdsJson)
            val bIds = parseIdList(fix.sideBParticipantIdsJson)

            aIds.forEach { id ->
                map[id]?.let { acc ->
                    acc.played++
                    acc.ptsFor += sA
                    acc.ptsAgainst += sB
                    when {
                        fix.isDraw || sA == sB -> { acc.draws++; acc.tablePts += 1 }
                        fix.winnerSide == TeamSide.TEAM_A.name || sA > sB -> { acc.wins++; acc.tablePts += 3 }
                        else -> acc.losses++
                    }
                }
            }
            bIds.forEach { id ->
                map[id]?.let { acc ->
                    acc.played++
                    acc.ptsFor += sB
                    acc.ptsAgainst += sA
                    when {
                        fix.isDraw || sA == sB -> { acc.draws++; acc.tablePts += 1 }
                        fix.winnerSide == TeamSide.TEAM_B.name || sB > sA -> { acc.wins++; acc.tablePts += 3 }
                        else -> acc.losses++
                    }
                }
            }
        }

        val totalFixtureEntries = fixtures.count { it.status == FixtureStatus.COMPLETED.name } * 2
        val globalAvgPoints = if (totalFixtureEntries > 0) {
            fixtures.filter { it.status == FixtureStatus.COMPLETED.name }
                .sumOf { (it.scoreA ?: 0) + (it.scoreB ?: 0) }
                .toFloat() / totalFixtureEntries.toFloat()
        } else 0f

        val unsorted = participants.map { p ->
            val acc = map[p.id] ?: Acc()
            val compPts = if (byeCompensation && p.byesCount > 0) {
                val avg = if (acc.played > 0) acc.ptsFor.toFloat() / acc.played.toFloat() else globalAvgPoints
                (avg * p.byesCount).roundToInt()
            } else {
                p.bonusCompPoints
            }
            StandingRow(
                rank = 0,
                participantId = p.id,
                label = if (eventType.isIndividualRotation) p.player1Name else p.teamLabel,
                subLabel = if (eventType.isIndividualRotation) "" else listOf(p.player1Name, p.player2Name).filter { it.isNotBlank() }.joinToString(" / "),
                groupIndex = p.groupIndex,
                played = acc.played,
                wins = acc.wins,
                draws = acc.draws,
                losses = acc.losses,
                pointsFor = acc.ptsFor,
                pointsAgainst = acc.ptsAgainst,
                byes = p.byesCount,
                bonusComp = compPts,
                tablePoints = acc.tablePts
            )
        }

        val sorted = if (eventType.isSocialRotation) {
            unsorted.sortedWith(
                compareByDescending<StandingRow> { it.totalScore }
                    .thenByDescending { it.diff }
                    .thenByDescending { it.wins }
            )
        } else {
            unsorted.sortedWith(
                compareByDescending<StandingRow> { it.tablePoints }
                    .thenByDescending { it.diff }
                    .thenByDescending { it.pointsFor }
                    .thenByDescending { it.wins }
            )
        }

        return sorted.mapIndexed { idx, row -> row.copy(rank = idx + 1) }
    }

    fun parseIdList(json: String): List<Long> {
        val cleaned = json.trim().removePrefix("[").removeSuffix("]")
        if (cleaned.isBlank()) return emptyList()
        return cleaned.split(",").mapNotNull { it.trim().toLongOrNull() }
    }

    fun encodeIdList(ids: List<Long>): String = ids.joinToString(prefix = "[", postfix = "]", separator = ",")
}
