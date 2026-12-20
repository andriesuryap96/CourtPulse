package com.example.engine

import com.example.model.CompletedSetScore
import com.example.model.CourtSide
import com.example.model.DeuceRule
import com.example.model.FinalSetRule
import com.example.model.GameMomentumItem
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.MatchSnapshot
import com.example.model.MatchStats
import com.example.model.PointEventData
import com.example.model.PointsServeRule
import com.example.model.RaceToCapRule
import com.example.model.StatTag
import com.example.model.TeamMatchStats
import com.example.model.TeamSide
import com.example.model.TotalGamesTieRule
import com.example.model.TotalPointsTieRule
import kotlin.math.abs

object ScoringEngine {

    private data class SimState(
        val completedSets: MutableList<CompletedSetScore> = mutableListOf(),
        var gamesA: Int = 0,
        var gamesB: Int = 0,
        var setsWonA: Int = 0,
        var setsWonB: Int = 0,
        var ptsA: Int = 0,
        var ptsB: Int = 0,
        var inTiebreak: Boolean = false,
        var inSuperTiebreak: Boolean = false,
        var isTotalPointsDecidingExtra: Boolean = false,
        var tbTarget: Int = 7,
        var tbWinByTwo: Boolean = true,
        var isMatchOver: Boolean = false,
        var isDraw: Boolean = false,
        var winner: TeamSide? = null,
        var globalGameIndex: Int = 0,
        var tbStartingGlobalGameIndex: Int = 0,
        var justChangedEnds: Boolean = false,
        var lastGameWasTiebreak: Boolean = false
    )

    private fun serverForGlobalGame(config: MatchConfig, globalGameIdx: Int): Pair<TeamSide, Int> {
        val team = if (globalGameIdx % 2 == 0) config.initialServingTeam else config.initialServingTeam.other
        val baseIdx = if (team == TeamSide.TEAM_A) config.initialServerIndexA else config.initialServerIndexB
        val turnsForTeam = globalGameIdx / 2
        val playerIdx = if (config.isDoubles) (baseIdx + turnsForTeam) % 2 else 0
        return team to playerIdx
    }

    private fun serveSlotInfoForPoints(
        config: MatchConfig,
        totalPtsPlayed: Int,
        startingGlobalGameIdx: Int,
        isPointsOnlyMode: Boolean
    ): Triple<Pair<TeamSide, Int>, Int, Int> {
        val rule = if (isPointsOnlyMode) config.pointsServeRule else PointsServeRule.TIEBREAK_1_THEN_2
        val (offset, rem, total) = when (rule) {
            PointsServeRule.TIEBREAK_1_THEN_2 -> {
                if (totalPtsPlayed == 0) {
                    Triple(0, 1, 1)
                } else {
                    val shifted = totalPtsPlayed - 1
                    val turn = 1 + (shifted / 2)
                    val pos = shifted % 2
                    Triple(turn, 2 - pos, 2)
                }
            }
            PointsServeRule.EVERY_2 -> {
                val turn = totalPtsPlayed / 2
                val pos = totalPtsPlayed % 2
                Triple(turn, 2 - pos, 2)
            }
            PointsServeRule.EVERY_4 -> {
                val turn = totalPtsPlayed / 4
                val pos = totalPtsPlayed % 4
                Triple(turn, 4 - pos, 4)
            }
        }
        val server = serverForGlobalGame(config, startingGlobalGameIdx + offset)
        return Triple(server, rem, total)
    }

    private fun currentServerInfo(config: MatchConfig, state: SimState): Triple<TeamSide, Int, Pair<Int, Int>> {
        return if (state.inTiebreak || config.matchMode.isPointsOnly) {
            val (srv, rem, total) = serveSlotInfoForPoints(
                config = config,
                totalPtsPlayed = state.ptsA + state.ptsB,
                startingGlobalGameIdx = state.tbStartingGlobalGameIndex,
                isPointsOnlyMode = config.matchMode.isPointsOnly
            )
            Triple(srv.first, srv.second, rem to total)
        } else {
            val srv = serverForGlobalGame(config, state.globalGameIndex)
            Triple(srv.first, srv.second, 1 to 1)
        }
    }

    private fun checkDecidingPoint(config: MatchConfig, state: SimState): Pair<Boolean, Int> {
        if (state.inTiebreak || config.matchMode.isPointsOnly) return false to 0
        if (state.ptsA >= 3 && state.ptsA == state.ptsB) {
            val deuceNum = (state.ptsA - 3) + 1
            val maxAdv = config.deuceRule.maxAdvantages
            val deciding = maxAdv != null && deuceNum > maxAdv
            return deciding to deuceNum
        }
        return false to 0
    }

    private fun wouldWinStandardGame(config: MatchConfig, pA: Int, pB: Int, winner: TeamSide): Boolean {
        val nextA = if (winner == TeamSide.TEAM_A) pA + 1 else pA
        val nextB = if (winner == TeamSide.TEAM_B) pB + 1 else pB
        val w = if (winner == TeamSide.TEAM_A) nextA else nextB
        val l = if (winner == TeamSide.TEAM_A) nextB else nextA

        if (w >= 4 && w - l >= 2) return true

        val maxAdv = config.deuceRule.maxAdvantages
        if (maxAdv != null && pA >= 3 && pA == pB) {
            val deuceNum = (pA - 3) + 1
            if (deuceNum > maxAdv) return true
        }
        return false
    }

    private fun wouldWinTiebreakOrPoints(config: MatchConfig, state: SimState, winner: TeamSide): Pair<Boolean, Boolean> {
        // Returns (endsMatchOrSet, isDraw)
        val nextA = state.ptsA + if (winner == TeamSide.TEAM_A) 1 else 0
        val nextB = state.ptsB + if (winner == TeamSide.TEAM_B) 1 else 0
        val total = nextA + nextB

        if (config.matchMode == MatchMode.TOTAL_POINTS) {
            if (state.isTotalPointsDecidingExtra) {
                return true to false
            }
            if (total >= config.targetPoints) {
                return if (nextA == nextB) {
                    if (config.totalPointsTieRule == TotalPointsTieRule.ALLOW_DRAW) {
                        true to true
                    } else {
                        false to false // Enters extra deciding point
                    }
                } else {
                    true to false
                }
            }
            return false to false
        }

        val target = state.tbTarget
        val winByTwo = state.tbWinByTwo
        val w = if (winner == TeamSide.TEAM_A) nextA else nextB
        val l = if (winner == TeamSide.TEAM_A) nextB else nextA
        val won = if (winByTwo) w >= target && (w - l) >= 2 else w >= target
        return won to false
    }

    private fun setGamesNeeded(config: MatchConfig): Int = when (config.matchMode) {
        MatchMode.SETS -> config.gamesPerSet
        MatchMode.RACE_TO_GAMES -> config.targetGames
        MatchMode.TOTAL_GAMES -> config.targetGames
        MatchMode.RACE_TO_POINTS, MatchMode.TOTAL_POINTS -> 0
    }

    private fun isFinalSet(config: MatchConfig, state: SimState): Boolean =
        config.matchMode == MatchMode.SETS &&
            state.setsWonA == config.setsToWin - 1 &&
            state.setsWonB == config.setsToWin - 1

    private fun evaluateGameCompletion(
        config: MatchConfig,
        state: SimState,
        gameWinner: TeamSide
    ) {
        if (gameWinner == TeamSide.TEAM_A) state.gamesA++ else state.gamesB++
        state.ptsA = 0
        state.ptsB = 0
        state.globalGameIndex++

        when (config.matchMode) {
            MatchMode.TOTAL_GAMES -> {
                val played = state.gamesA + state.gamesB
                if (played >= config.targetGames) {
                    if (state.gamesA == state.gamesB) {
                        if (config.totalGamesTieRule == TotalGamesTieRule.ALLOW_DRAW) {
                            state.completedSets.add(CompletedSetScore(state.gamesA, state.gamesB))
                            state.isMatchOver = true
                            state.isDraw = true
                            state.winner = null
                        } else {
                            // Launch tiebreak
                            state.inTiebreak = true
                            state.tbTarget = config.tiebreakPoints
                            state.tbWinByTwo = true
                            state.tbStartingGlobalGameIndex = state.globalGameIndex
                        }
                    } else {
                        state.completedSets.add(CompletedSetScore(state.gamesA, state.gamesB))
                        state.isMatchOver = true
                        state.winner = if (state.gamesA > state.gamesB) TeamSide.TEAM_A else TeamSide.TEAM_B
                    }
                } else if (config.changeoverAlerts && played % 2 == 1) {
                    state.justChangedEnds = true
                }
            }

            MatchMode.RACE_TO_GAMES -> {
                val target = config.targetGames
                val gA = state.gamesA
                val gB = state.gamesB
                val diff = abs(gA - gB)
                val maxG = maxOf(gA, gB)

                val shouldTB = when (config.raceToCapRule) {
                    RaceToCapRule.TIEBREAK_AT_MINUS_ONE -> gA == target - 1 && gB == target - 1 && target >= 2
                    RaceToCapRule.TIEBREAK_AT_TARGET -> gA == target && gB == target
                    RaceToCapRule.WIN_BY_2 -> false
                }
                if (shouldTB) {
                    state.inTiebreak = true
                    state.tbTarget = config.tiebreakPoints
                    state.tbWinByTwo = true
                    state.tbStartingGlobalGameIndex = state.globalGameIndex
                } else if (maxG >= target && diff >= 2) {
                    state.completedSets.add(CompletedSetScore(gA, gB))
                    state.isMatchOver = true
                    state.winner = if (gA > gB) TeamSide.TEAM_A else TeamSide.TEAM_B
                } else if (config.changeoverAlerts && (gA + gB) % 2 == 1) {
                    state.justChangedEnds = true
                }
            }

            MatchMode.SETS -> {
                val target = config.gamesPerSet
                val gA = state.gamesA
                val gB = state.gamesB
                val diff = abs(gA - gB)
                val maxG = maxOf(gA, gB)
                val finalSet = isFinalSet(config, state)
                val useAdvSet = finalSet && config.finalSetRule == FinalSetRule.ADVANTAGE_SET

                if (!useAdvSet && gA == target && gB == target) {
                    state.inTiebreak = true
                    state.tbTarget = config.tiebreakPoints
                    state.tbWinByTwo = true
                    state.tbStartingGlobalGameIndex = state.globalGameIndex
                } else if (maxG >= target && diff >= 2) {
                    val setWinner = if (gA > gB) TeamSide.TEAM_A else TeamSide.TEAM_B
                    state.completedSets.add(CompletedSetScore(gA, gB))
                    if (setWinner == TeamSide.TEAM_A) state.setsWonA++ else state.setsWonB++
                    state.gamesA = 0
                    state.gamesB = 0
                    if (state.setsWonA >= config.setsToWin || state.setsWonB >= config.setsToWin) {
                        state.isMatchOver = true
                        state.winner = setWinner
                    } else if (isFinalSet(config, state) && config.finalSetRule == FinalSetRule.SUPER_TIEBREAK_10) {
                        state.inTiebreak = true
                        state.inSuperTiebreak = true
                        state.tbTarget = 10
                        state.tbWinByTwo = true
                        state.tbStartingGlobalGameIndex = state.globalGameIndex
                    } else if (config.changeoverAlerts) {
                        state.justChangedEnds = true
                    }
                } else if (config.changeoverAlerts && (gA + gB) % 2 == 1) {
                    state.justChangedEnds = true
                }
            }

            MatchMode.RACE_TO_POINTS, MatchMode.TOTAL_POINTS -> Unit
        }
    }

    private fun initSimState(config: MatchConfig): SimState {
        return when (config.matchMode) {
            MatchMode.RACE_TO_POINTS -> SimState(
                inTiebreak = true,
                tbTarget = config.targetPoints,
                tbWinByTwo = config.pointsWinByTwo,
                tbStartingGlobalGameIndex = 0
            )
            MatchMode.TOTAL_POINTS -> SimState(
                inTiebreak = true,
                tbTarget = config.targetPoints,
                tbWinByTwo = false,
                tbStartingGlobalGameIndex = 0
            )
            else -> SimState()
        }
    }

    fun evaluate(config: MatchConfig, events: List<PointEventData>): MatchSnapshot {
        val state = initSimState(config)

        var ptsWonA = 0; var ptsWonB = 0
        var srvPtsWonA = 0; var srvPtsPlayedA = 0
        var srvPtsWonB = 0; var srvPtsPlayedB = 0
        var retPtsWonA = 0; var retPtsPlayedA = 0
        var retPtsWonB = 0; var retPtsPlayedB = 0
        var srvGamesHeldA = 0; var srvGamesPlayedA = 0
        var srvGamesHeldB = 0; var srvGamesPlayedB = 0
        var bpWonA = 0; var bpFacedA = 0
        var bpWonB = 0; var bpFacedB = 0
        var acesA = 0; var acesB = 0
        var dfA = 0; var dfB = 0
        var winA = 0; var winB = 0
        var ueA = 0; var ueB = 0
        var streakA = 0; var streakB = 0
        var maxStreakA = 0; var maxStreakB = 0
        var maxLeadA = 0; var maxLeadB = 0
        var decidingPointsPlayed = 0
        var gamesWonTotalA = 0; var gamesWonTotalB = 0
        val momentum = mutableListOf<GameMomentumItem>()

        for (event in events) {
            if (state.isMatchOver) break
            state.justChangedEnds = false

            val (activeSrvTeam, _, _) = currentServerInfo(config, state)
            val pointWinner = event.winnerTeam
            val isDecidingBefore = checkDecidingPoint(config, state).first

            // Break point detection prior to awarding point (only in standard games)
            val isBPForA = !state.inTiebreak && !config.matchMode.isPointsOnly &&
                activeSrvTeam == TeamSide.TEAM_B &&
                wouldWinStandardGame(config, state.ptsA, state.ptsB, TeamSide.TEAM_A)
            val isBPForB = !state.inTiebreak && !config.matchMode.isPointsOnly &&
                activeSrvTeam == TeamSide.TEAM_A &&
                wouldWinStandardGame(config, state.ptsA, state.ptsB, TeamSide.TEAM_B)

            if (isBPForA) {
                bpFacedB++
                if (pointWinner == TeamSide.TEAM_A) bpWonA++
            }
            if (isBPForB) {
                bpFacedA++
                if (pointWinner == TeamSide.TEAM_B) bpWonB++
            }

            // Raw points stats
            if (pointWinner == TeamSide.TEAM_A) {
                ptsWonA++
                streakA++; streakB = 0
                if (streakA > maxStreakA) maxStreakA = streakA
            } else {
                ptsWonB++
                streakB++; streakA = 0
                if (streakB > maxStreakB) maxStreakB = streakB
            }
            val lead = ptsWonA - ptsWonB
            if (lead > maxLeadA) maxLeadA = lead
            if (-lead > maxLeadB) maxLeadB = -lead

            if (activeSrvTeam == TeamSide.TEAM_A) {
                srvPtsPlayedA++; retPtsPlayedB++
                if (pointWinner == TeamSide.TEAM_A) srvPtsWonA++ else retPtsWonB++
            } else {
                srvPtsPlayedB++; retPtsPlayedA++
                if (pointWinner == TeamSide.TEAM_B) srvPtsWonB++ else retPtsWonA++
            }

            // Tag stats (note: DF credits server team with DF even though opponent won point)
            when (event.statTag) {
                StatTag.ACE -> if (activeSrvTeam == TeamSide.TEAM_A) acesA++ else acesB++
                StatTag.WINNER -> if (pointWinner == TeamSide.TEAM_A) winA++ else winB++
                StatTag.DOUBLE_FAULT -> if (activeSrvTeam == TeamSide.TEAM_A) dfA++ else dfB++
                StatTag.UNFORCED_ERROR -> if (pointWinner.other == TeamSide.TEAM_A) ueA++ else ueB++
                StatTag.NONE -> Unit
            }

            if (isDecidingBefore) decidingPointsPlayed++

            // Advance score
            if (config.matchMode.isPointsOnly || state.inTiebreak) {
                val (ends, draw) = wouldWinTiebreakOrPoints(config, state, pointWinner)
                if (pointWinner == TeamSide.TEAM_A) state.ptsA++ else state.ptsB++

                val totalTbPts = state.ptsA + state.ptsB
                if (config.changeoverAlerts && totalTbPts > 0 && totalTbPts % 6 == 0 && !ends) {
                    state.justChangedEnds = true
                }

                if (config.matchMode == MatchMode.TOTAL_POINTS && !ends &&
                    totalTbPts == config.targetPoints && state.ptsA == state.ptsB &&
                    config.totalPointsTieRule == TotalPointsTieRule.DECIDING_POINT
                ) {
                    state.isTotalPointsDecidingExtra = true
                } else if (ends) {
                    if (config.matchMode.isPointsOnly) {
                        state.completedSets.add(CompletedSetScore(state.ptsA, state.ptsB, isSuperTiebreak = true))
                        state.isMatchOver = true
                        state.isDraw = draw
                        state.winner = if (draw) null else pointWinner
                    } else if (state.inSuperTiebreak) {
                        state.completedSets.add(
                            CompletedSetScore(
                                gamesA = if (pointWinner == TeamSide.TEAM_A) 1 else 0,
                                gamesB = if (pointWinner == TeamSide.TEAM_B) 1 else 0,
                                tiebreakA = state.ptsA,
                                tiebreakB = state.ptsB,
                                isSuperTiebreak = true
                            )
                        )
                        if (pointWinner == TeamSide.TEAM_A) state.setsWonA++ else state.setsWonB++
                        state.isMatchOver = true
                        state.winner = pointWinner
                    } else {
                        val tbA = state.ptsA
                        val tbB = state.ptsB
                        val finalGamesA = state.gamesA + if (pointWinner == TeamSide.TEAM_A) 1 else 0
                        val finalGamesB = state.gamesB + if (pointWinner == TeamSide.TEAM_B) 1 else 0
                        if (pointWinner == TeamSide.TEAM_A) gamesWonTotalA++ else gamesWonTotalB++
                        momentum.add(
                            GameMomentumItem(
                                setNumber = state.completedSets.size + 1,
                                gameNumber = finalGamesA + finalGamesB,
                                winner = pointWinner,
                                server = activeSrvTeam,
                                wasBreak = false,
                                wasDecidingPoint = false,
                                wasTiebreak = true,
                                scoreAfter = "$finalGamesA-$finalGamesB ($tbA-$tbB)"
                            )
                        )
                        state.completedSets.add(CompletedSetScore(finalGamesA, finalGamesB, tbA, tbB))
                        if (config.matchMode == MatchMode.SETS) {
                            if (pointWinner == TeamSide.TEAM_A) state.setsWonA++ else state.setsWonB++
                            state.gamesA = 0
                            state.gamesB = 0
                            state.ptsA = 0
                            state.ptsB = 0
                            state.inTiebreak = false
                            state.globalGameIndex++
                            if (state.setsWonA >= config.setsToWin || state.setsWonB >= config.setsToWin) {
                                state.isMatchOver = true
                                state.winner = pointWinner
                            } else if (isFinalSet(config, state) && config.finalSetRule == FinalSetRule.SUPER_TIEBREAK_10) {
                                state.inTiebreak = true
                                state.inSuperTiebreak = true
                                state.tbTarget = 10
                                state.tbWinByTwo = true
                                state.tbStartingGlobalGameIndex = state.globalGameIndex
                            } else if (config.changeoverAlerts) {
                                state.justChangedEnds = true
                            }
                        } else {
                            // Race to N or Total Games tiebreak ends the match
                            state.gamesA = finalGamesA
                            state.gamesB = finalGamesB
                            state.isMatchOver = true
                            state.winner = pointWinner
                        }
                    }
                }
            } else {
                val gameWon = wouldWinStandardGame(config, state.ptsA, state.ptsB, pointWinner)
                if (gameWon) {
                    if (pointWinner == TeamSide.TEAM_A) gamesWonTotalA++ else gamesWonTotalB++
                    if (activeSrvTeam == TeamSide.TEAM_A) {
                        srvGamesPlayedA++
                        if (pointWinner == TeamSide.TEAM_A) srvGamesHeldA++
                    } else {
                        srvGamesPlayedB++
                        if (pointWinner == TeamSide.TEAM_B) srvGamesHeldB++
                    }
                    val nextGA = state.gamesA + if (pointWinner == TeamSide.TEAM_A) 1 else 0
                    val nextGB = state.gamesB + if (pointWinner == TeamSide.TEAM_B) 1 else 0
                    momentum.add(
                        GameMomentumItem(
                            setNumber = state.completedSets.size + 1,
                            gameNumber = nextGA + nextGB,
                            winner = pointWinner,
                            server = activeSrvTeam,
                            wasBreak = pointWinner != activeSrvTeam,
                            wasDecidingPoint = isDecidingBefore,
                            wasTiebreak = false,
                            scoreAfter = "$nextGA-$nextGB"
                        )
                    )
                    evaluateGameCompletion(config, state, pointWinner)
                } else {
                    if (pointWinner == TeamSide.TEAM_A) state.ptsA++ else state.ptsB++
                }
            }
        }

        // Compute display labels & live callouts
        val (srvTeam, srvIdx, turnSlots) = currentServerInfo(config, state)
        val (isDeciding, deuceNum) = checkDecidingPoint(config, state)
        val totalCurrentPts = state.ptsA + state.ptsB
        val courtSide = if (totalCurrentPts % 2 == 0) CourtSide.DEUCE else CourtSide.AD

        val (dispA, dispB) = computeDisplayScores(config, state, isDeciding)
        val decidingLabel = when {
            isDeciding && config.deuceRule == DeuceRule.STAR_POINT -> "STAR POINT ★"
            isDeciding -> "GOLDEN POINT"
            state.isTotalPointsDecidingExtra -> "NEXT POINT WINS"
            else -> null
        }

        val isBpA = !state.isMatchOver && !state.inTiebreak && !config.matchMode.isPointsOnly &&
            srvTeam == TeamSide.TEAM_B && wouldWinStandardGame(config, state.ptsA, state.ptsB, TeamSide.TEAM_A)
        val isBpB = !state.isMatchOver && !state.inTiebreak && !config.matchMode.isPointsOnly &&
            srvTeam == TeamSide.TEAM_A && wouldWinStandardGame(config, state.ptsA, state.ptsB, TeamSide.TEAM_B)

        val (spA, mpA) = predictPointImpact(config, state, TeamSide.TEAM_A)
        val (spB, mpB) = predictPointImpact(config, state, TeamSide.TEAM_B)

        val isLastGame = !state.isMatchOver && config.matchMode == MatchMode.TOTAL_GAMES &&
            !state.inTiebreak && (state.gamesA + state.gamesB) == config.targetGames - 1
        val isLastPoint = !state.isMatchOver && config.matchMode == MatchMode.TOTAL_POINTS &&
            !state.isTotalPointsDecidingExtra && (state.ptsA + state.ptsB) == config.targetPoints - 1

        val progressPill = when (config.matchMode) {
            MatchMode.TOTAL_GAMES -> if (state.inTiebreak) {
                "DECIDING TB"
            } else {
                val g = (state.gamesA + state.gamesB + if (state.isMatchOver) 0 else 1).coerceAtMost(config.targetGames)
                "GAME $g / ${config.targetGames}"
            }
            MatchMode.RACE_TO_GAMES -> if (state.inTiebreak) "TIEBREAK TO ${state.tbTarget}" else "RACE TO ${config.targetGames}"
            MatchMode.TOTAL_POINTS -> if (state.isTotalPointsDecidingExtra) {
                "DECIDING PT"
            } else {
                val p = (state.ptsA + state.ptsB + if (state.isMatchOver) 0 else 1).coerceAtMost(config.targetPoints)
                "PT $p / ${config.targetPoints}"
            }
            MatchMode.RACE_TO_POINTS -> "RACE TO ${config.targetPoints} PT"
            MatchMode.SETS -> when {
                state.inSuperTiebreak -> "SUPER TB · 10 PT"
                state.inTiebreak -> "TIEBREAK · ${state.tbTarget} PT"
                else -> "SET ${state.completedSets.size + if (state.isMatchOver) 0 else 1}"
            }
        }

        val statusLine = buildStatusLine(config, state, isDeciding, deuceNum, isLastGame, isLastPoint)
        val finalSummary = buildScoreSummary(config, state)

        val stats = MatchStats(
            teamA = TeamMatchStats(
                totalPointsWon = ptsWonA,
                gamesWon = gamesWonTotalA,
                servicePointsWon = srvPtsWonA,
                servicePointsPlayed = srvPtsPlayedA,
                returnPointsWon = retPtsWonA,
                returnPointsPlayed = retPtsPlayedA,
                serviceGamesHeld = srvGamesHeldA,
                serviceGamesPlayed = srvGamesPlayedA,
                breakPointsWon = bpWonA,
                breakPointsFaced = bpFacedA,
                aces = acesA,
                doubleFaults = dfA,
                winners = winA,
                unforcedErrors = ueA,
                longestPointStreak = maxStreakA,
                maxLeadPoints = maxLeadA
            ),
            teamB = TeamMatchStats(
                totalPointsWon = ptsWonB,
                gamesWon = gamesWonTotalB,
                servicePointsWon = srvPtsWonB,
                servicePointsPlayed = srvPtsPlayedB,
                returnPointsWon = retPtsWonB,
                returnPointsPlayed = retPtsPlayedB,
                serviceGamesHeld = srvGamesHeldB,
                serviceGamesPlayed = srvGamesPlayedB,
                breakPointsWon = bpWonB,
                breakPointsFaced = bpFacedB,
                aces = acesB,
                doubleFaults = dfB,
                winners = winB,
                unforcedErrors = ueB,
                longestPointStreak = maxStreakB,
                maxLeadPoints = maxLeadB
            ),
            totalPointsPlayed = ptsWonA + ptsWonB,
            decidingPointsPlayed = decidingPointsPlayed,
            momentum = momentum
        )

        return MatchSnapshot(
            completedSets = state.completedSets.toList(),
            currentGamesA = state.gamesA,
            currentGamesB = state.gamesB,
            setsWonA = state.setsWonA,
            setsWonB = state.setsWonB,
            rawPointsA = state.ptsA,
            rawPointsB = state.ptsB,
            displayScoreA = dispA,
            displayScoreB = dispB,
            isInTiebreak = state.inTiebreak,
            isSuperTiebreak = state.inSuperTiebreak,
            isPointsOnlyMode = config.matchMode.isPointsOnly,
            tiebreakTarget = state.tbTarget,
            tiebreakWinByTwo = state.tbWinByTwo,
            servingTeam = srvTeam,
            servingPlayerIndex = srvIdx,
            courtSide = courtSide,
            servesRemainingInTurn = turnSlots.first,
            servesTotalInTurn = turnSlots.second,
            deuceCount = deuceNum,
            isDecidingPoint = isDeciding,
            decidingPointLabel = decidingLabel,
            isBreakPointA = isBpA,
            isBreakPointB = isBpB,
            isSetPointA = spA,
            isSetPointB = spB,
            isMatchPointA = mpA,
            isMatchPointB = mpB,
            isLastGame = isLastGame,
            isLastPoint = isLastPoint,
            isNextPointWins = state.isTotalPointsDecidingExtra,
            isChangeEnds = state.justChangedEnds && !state.isMatchOver,
            progressPillText = progressPill,
            statusLine = statusLine,
            isMatchOver = state.isMatchOver,
            isDraw = state.isDraw,
            winnerTeam = state.winner,
            finalScoreSummary = finalSummary,
            stats = stats
        )
    }

    private fun computeDisplayScores(config: MatchConfig, state: SimState, isDeciding: Boolean): Pair<String, String> {
        if (config.matchMode.isPointsOnly || state.inTiebreak) {
            return state.ptsA.toString() to state.ptsB.toString()
        }
        val pA = state.ptsA
        val pB = state.ptsB
        if (pA >= 3 && pB >= 3) {
            return when {
                pA == pB && isDeciding -> {
                    val mark = if (config.deuceRule == DeuceRule.STAR_POINT) "★" else "GP"
                    mark to mark
                }
                pA == pB -> "40" to "40"
                pA > pB -> "AD" to "40"
                else -> "40" to "AD"
            }
        }
        val labels = listOf("0", "15", "30", "40")
        return labels.getOrElse(pA) { "40" } to labels.getOrElse(pB) { "40" }
    }

    private fun predictPointImpact(config: MatchConfig, state: SimState, side: TeamSide): Pair<Boolean, Boolean> {
        if (state.isMatchOver) return false to false
        val copy = state.copy(completedSets = state.completedSets.toMutableList())
        if (config.matchMode.isPointsOnly || copy.inTiebreak) {
            val (ends, draw) = wouldWinTiebreakOrPoints(config, copy, side)
            if (!ends || draw) return false to false
            if (config.matchMode.isPointsOnly) return false to true
            if (copy.inSuperTiebreak) return true to true
            val setsNow = if (side == TeamSide.TEAM_A) copy.setsWonA else copy.setsWonB
            return if (config.matchMode == MatchMode.SETS) {
                true to (setsNow + 1 >= config.setsToWin)
            } else {
                false to true
            }
        } else {
            if (!wouldWinStandardGame(config, copy.ptsA, copy.ptsB, side)) return false to false
            val beforeSets = if (side == TeamSide.TEAM_A) copy.setsWonA else copy.setsWonB
            evaluateGameCompletion(config, copy, side)
            val afterSets = if (side == TeamSide.TEAM_A) copy.setsWonA else copy.setsWonB
            val isMP = copy.isMatchOver && !copy.isDraw && copy.winner == side
            val isSP = config.matchMode == MatchMode.SETS && afterSets > beforeSets
            return isSP to isMP
        }
    }

    private fun buildStatusLine(
        config: MatchConfig,
        state: SimState,
        isDeciding: Boolean,
        deuceNum: Int,
        isLastGame: Boolean,
        isLastPoint: Boolean
    ): String? {
        if (state.isMatchOver) {
            return if (state.isDraw) "MATCH DRAW" else "MATCH COMPLETE"
        }
        if (state.isTotalPointsDecidingExtra) return "SUDDEN DEATH · NEXT POINT WINS"
        if (isDeciding) {
            val tag = if (config.deuceRule == DeuceRule.STAR_POINT) "STAR POINT ★" else "GOLDEN POINT"
            return if (config.isMixedDoubles) {
                "$tag · SAME-GENDER RECEIVER"
            } else {
                "$tag · RECEIVER PICKS SIDE"
            }
        }
        if (!state.inTiebreak && !config.matchMode.isPointsOnly && deuceNum > 0) {
            return when (config.deuceRule) {
                DeuceRule.ONE_DEUCE_GOLDEN -> "DEUCE 1/1 · NEXT DEUCE = GOLDEN PT"
                DeuceRule.STAR_POINT -> "DEUCE $deuceNum/2 · ${if (deuceNum == 2) "NEXT = STAR PT ★" else "ADVANTAGE"}"
                DeuceRule.ADVANTAGE -> if (deuceNum > 1) "DEUCE #$deuceNum" else "DEUCE"
                DeuceRule.GOLDEN_POINT -> "GOLDEN POINT"
            }
        }
        if (isLastGame) return "FINAL GAME"
        if (isLastPoint) return "FINAL POINT"
        if (state.justChangedEnds) return "CHANGE ENDS"
        return null
    }

    private fun buildScoreSummary(config: MatchConfig, state: SimState): String {
        return when (config.matchMode) {
            MatchMode.RACE_TO_POINTS -> {
                val suffix = if (state.isMatchOver) " TB" else " PT"
                "${state.ptsA}-${state.ptsB}$suffix"
            }
            MatchMode.TOTAL_POINTS -> {
                val suffix = if (state.isDraw) " DRAW" else " PTS"
                "${state.ptsA}-${state.ptsB}$suffix"
            }
            MatchMode.RACE_TO_GAMES, MatchMode.TOTAL_GAMES -> {
                val base = "${state.gamesA}-${state.gamesB}"
                val tb = state.completedSets.lastOrNull()?.let {
                    if (it.tiebreakA != null && it.tiebreakB != null) " (${it.tiebreakA}-${it.tiebreakB})" else ""
                } ?: ""
                val drawSuffix = if (state.isDraw) " DRAW" else ""
                "$base$tb$drawSuffix"
            }
            MatchMode.SETS -> {
                val parts = state.completedSets.map { s ->
                    if (s.isSuperTiebreak && s.tiebreakA != null && s.tiebreakB != null) {
                        "[${s.tiebreakA}-${s.tiebreakB}]"
                    } else if (s.tiebreakA != null && s.tiebreakB != null) {
                        "${s.gamesA}-${s.gamesB}(${minOf(s.tiebreakA, s.tiebreakB)})"
                    } else {
                        "${s.gamesA}-${s.gamesB}"
                    }
                }.toMutableList()
                if (!state.isMatchOver) {
                    parts.add("${state.gamesA}-${state.gamesB}")
                }
                if (parts.isEmpty()) "0-0" else parts.joinToString(", ")
            }
        }
    }

    fun formatDuration(seconds: Long): String {
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    fun buildShareText(config: MatchConfig, snapshot: MatchSnapshot, durationSeconds: Long): String {
        val outcome = when {
            snapshot.isDraw -> "DRAW"
            snapshot.winnerTeam != null -> "${config.displayName(snapshot.winnerTeam)} won"
            else -> "In progress"
        }
        return buildString {
            appendLine("${config.sport.displayName} Match — CourtPulse")
            appendLine("${config.displayName(TeamSide.TEAM_A)} vs ${config.displayName(TeamSide.TEAM_B)}")
            appendLine("Score: ${snapshot.finalScoreSummary} ($outcome)")
            appendLine("Format: ${config.formatBadgeText()}")
            appendLine("Duration: ${formatDuration(durationSeconds)}")
            appendLine()
            appendLine("Points: ${snapshot.stats.teamA.totalPointsWon} – ${snapshot.stats.teamB.totalPointsWon}")
            if (config.matchMode.isGameBased) {
                appendLine("Games: ${snapshot.stats.teamA.gamesWon} – ${snapshot.stats.teamB.gamesWon}")
                appendLine("Hold %: ${snapshot.stats.teamA.holdPct}% – ${snapshot.stats.teamB.holdPct}%")
            }
            if (snapshot.stats.teamA.aces > 0 || snapshot.stats.teamB.aces > 0) {
                appendLine("Aces: ${snapshot.stats.teamA.aces} – ${snapshot.stats.teamB.aces}")
            }
            if (snapshot.stats.teamA.winners > 0 || snapshot.stats.teamB.winners > 0) {
                appendLine("Winners: ${snapshot.stats.teamA.winners} – ${snapshot.stats.teamB.winners}")
            }
        }.trim()
    }
}
