package com.example.model

import com.squareup.moshi.JsonClass

enum class Sport(val displayName: String) {
    TENNIS("Tennis"),
    PADEL("Padel")
}

enum class TeamSide {
    TEAM_A,
    TEAM_B;

    val other: TeamSide
        get() = if (this == TEAM_A) TEAM_B else TEAM_A
}

enum class MatchMode(val label: String, val shortLabel: String) {
    SETS("Standard Sets", "Sets"),
    RACE_TO_GAMES("Race to N Games", "Race Games"),
    TOTAL_GAMES("Fixed Total Games", "Total Games"),
    RACE_TO_POINTS("Race to N Points", "Race Points"),
    TOTAL_POINTS("Fixed Total Points", "Total Points");

    val isPointsOnly: Boolean
        get() = this == RACE_TO_POINTS || this == TOTAL_POINTS

    val isGameBased: Boolean
        get() = !isPointsOnly
}

enum class DeuceRule(val label: String, val shortLabel: String, val maxAdvantages: Int?) {
    GOLDEN_POINT("Golden Point (No-Ad)", "Golden Pt", 0),
    ONE_DEUCE_GOLDEN("1 Deuce → Golden Pt", "1 Deuce → GP", 1),
    STAR_POINT("2 Deuces → Star Point", "Star Pt", 2),
    ADVANTAGE("Unlimited Advantage", "Advantage", null)
}

enum class FinalSetRule(val label: String, val shortLabel: String) {
    TIEBREAK("Tiebreak", "TB"),
    SUPER_TIEBREAK_10("10-Pt Super Tiebreak", "Super TB"),
    ADVANTAGE_SET("Play Out (Win by 2)", "Win by 2")
}

enum class RaceToCapRule(val label: String, val shortLabel: String) {
    TIEBREAK_AT_MINUS_ONE("Tiebreak at N-1–N-1", "TB at N-1"),
    TIEBREAK_AT_TARGET("Tiebreak at N–N", "TB at N"),
    WIN_BY_2("Win by 2", "Win by 2")
}

enum class TotalGamesTieRule(val label: String, val shortLabel: String) {
    ALLOW_DRAW("Allow Draw", "Allow Draw"),
    TIEBREAK_IF_TIED("Tiebreak if Tied", "TB if Tied")
}

enum class TotalPointsTieRule(val label: String, val shortLabel: String) {
    ALLOW_DRAW("Allow Draw", "Allow Draw"),
    DECIDING_POINT("Deciding Next Point", "Next Pt Wins")
}

enum class PointsServeRule(val label: String, val shortLabel: String) {
    TIEBREAK_1_THEN_2("Standard (1, then 2)", "1-2-2"),
    EVERY_2("Every 2 Points", "Every 2"),
    EVERY_4("Every 4 Points", "Every 4")
}

enum class StatTag(val label: String, val shortLabel: String) {
    NONE("None", "—"),
    ACE("Ace", "Ace"),
    WINNER("Winner", "Winner"),
    DOUBLE_FAULT("Double Fault", "DF"),
    UNFORCED_ERROR("Unforced Error", "UE")
}

enum class MatchStatus {
    IN_PROGRESS,
    COMPLETED,
    ABANDONED
}

enum class CourtSide(val label: String) {
    DEUCE("DEUCE SIDE"),
    AD("AD SIDE")
}

@JsonClass(generateAdapter = true)
data class MatchConfig(
    val sport: Sport = Sport.PADEL,
    val isDoubles: Boolean = true,
    val teamAName: String = "Team A",
    val teamBName: String = "Team B",
    val teamAPlayer1: String = "Player A1",
    val teamAPlayer2: String = "Player A2",
    val teamBPlayer1: String = "Player B1",
    val teamBPlayer2: String = "Player B2",
    val matchMode: MatchMode = MatchMode.RACE_TO_GAMES,
    val setsToWin: Int = 2,
    val gamesPerSet: Int = 6,
    val targetGames: Int = 4,
    val raceToCapRule: RaceToCapRule = RaceToCapRule.TIEBREAK_AT_MINUS_ONE,
    val totalGamesTieRule: TotalGamesTieRule = TotalGamesTieRule.ALLOW_DRAW,
    val targetPoints: Int = 7,
    val pointsWinByTwo: Boolean = true,
    val totalPointsTieRule: TotalPointsTieRule = TotalPointsTieRule.ALLOW_DRAW,
    val pointsServeRule: PointsServeRule = PointsServeRule.TIEBREAK_1_THEN_2,
    val deuceRule: DeuceRule = DeuceRule.ONE_DEUCE_GOLDEN,
    val finalSetRule: FinalSetRule = FinalSetRule.TIEBREAK,
    val tiebreakPoints: Int = 7,
    val initialServingTeam: TeamSide = TeamSide.TEAM_A,
    val initialServerIndexA: Int = 0,
    val initialServerIndexB: Int = 0,
    val keepScreenOn: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val changeoverAlerts: Boolean = true,
    val isMixedDoubles: Boolean = false,
    val voiceAnnouncements: Boolean = false,
    val teamAPlayer1Gender: String = "UNSPECIFIED",
    val teamAPlayer2Gender: String = "UNSPECIFIED",
    val teamBPlayer1Gender: String = "UNSPECIFIED",
    val teamBPlayer2Gender: String = "UNSPECIFIED",
    val linkedPlayerA1Id: Long? = null,
    val linkedPlayerA2Id: Long? = null,
    val linkedPlayerB1Id: Long? = null,
    val linkedPlayerB2Id: Long? = null,
    val eventFixtureId: Long? = null,
    val liveRoomCode: String? = null
) {
    fun displayName(team: TeamSide): String =
        if (team == TeamSide.TEAM_A) teamAName.ifBlank { "Team A" } else teamBName.ifBlank { "Team B" }

    fun playerName(team: TeamSide, index: Int): String = if (team == TeamSide.TEAM_A) {
        if (!isDoubles || index == 0) teamAPlayer1.ifBlank { teamAName } else teamAPlayer2.ifBlank { teamAName }
    } else {
        if (!isDoubles || index == 0) teamBPlayer1.ifBlank { teamBName } else teamBPlayer2.ifBlank { teamBName }
    }

    fun formatBadgeText(): String = when (matchMode) {
        MatchMode.SETS -> "BO${setsToWin * 2 - 1} · ${deuceRule.shortLabel}"
        MatchMode.RACE_TO_GAMES -> "Race to $targetGames · ${deuceRule.shortLabel}"
        MatchMode.TOTAL_GAMES -> "Total $targetGames G · ${deuceRule.shortLabel}"
        MatchMode.RACE_TO_POINTS -> "Race to $targetPoints Pt · ${pointsServeRule.shortLabel}"
        MatchMode.TOTAL_POINTS -> "Total $targetPoints Pt · ${pointsServeRule.shortLabel}"
    }
}

data class MatchPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val apply: (MatchConfig) -> MatchConfig
)

val RecreationalPresets: List<MatchPreset> = listOf(
    MatchPreset(
        id = "total_4",
        title = "Quick 4 Games",
        subtitle = "Total 4 games · Golden Pt",
        tag = "AMATEUR",
        apply = {
            it.copy(
                matchMode = MatchMode.TOTAL_GAMES,
                targetGames = 4,
                totalGamesTieRule = TotalGamesTieRule.ALLOW_DRAW,
                deuceRule = DeuceRule.GOLDEN_POINT
            )
        }
    ),
    MatchPreset(
        id = "race_4",
        title = "Race to 4",
        subtitle = "First to 4 · 1 Deuce → GP",
        tag = "POPULAR",
        apply = {
            it.copy(
                matchMode = MatchMode.RACE_TO_GAMES,
                targetGames = 4,
                raceToCapRule = RaceToCapRule.TIEBREAK_AT_MINUS_ONE,
                deuceRule = DeuceRule.ONE_DEUCE_GOLDEN,
                tiebreakPoints = 7
            )
        }
    ),
    MatchPreset(
        id = "tb_7",
        title = "7-Pt Tiebreak",
        subtitle = "Race to 7 · Win by 2 · 1-2-2",
        tag = "FAST",
        apply = {
            it.copy(
                matchMode = MatchMode.RACE_TO_POINTS,
                targetPoints = 7,
                pointsWinByTwo = true,
                pointsServeRule = PointsServeRule.TIEBREAK_1_THEN_2
            )
        }
    ),
    MatchPreset(
        id = "pts_16",
        title = "16-Pt Shootout",
        subtitle = "Total 16 pts · Every 4 serves",
        tag = "SOCIAL",
        apply = {
            it.copy(
                matchMode = MatchMode.TOTAL_POINTS,
                targetPoints = 16,
                totalPointsTieRule = TotalPointsTieRule.ALLOW_DRAW,
                pointsServeRule = PointsServeRule.EVERY_4
            )
        }
    ),
    MatchPreset(
        id = "casual_set",
        title = "Casual Set",
        subtitle = "1 set to 6 · Star Point",
        tag = "FIP 2026",
        apply = {
            it.copy(
                matchMode = MatchMode.SETS,
                setsToWin = 1,
                gamesPerSet = 6,
                deuceRule = DeuceRule.STAR_POINT,
                finalSetRule = FinalSetRule.TIEBREAK,
                tiebreakPoints = 7
            )
        }
    ),
    MatchPreset(
        id = "full_match",
        title = "Full Match",
        subtitle = "Best of 3 · Advantage",
        tag = "CLASSIC",
        apply = {
            it.copy(
                matchMode = MatchMode.SETS,
                setsToWin = 2,
                gamesPerSet = 6,
                deuceRule = DeuceRule.ADVANTAGE,
                finalSetRule = FinalSetRule.TIEBREAK,
                tiebreakPoints = 7
            )
        }
    )
)

data class PointEventData(
    val sequenceIndex: Int,
    val winnerTeam: TeamSide,
    val serverTeam: TeamSide,
    val serverPlayerIndex: Int,
    val wasSecondServe: Boolean,
    val statTag: StatTag,
    val timestampMs: Long,
    val elapsedMatchSeconds: Long
)

data class CompletedSetScore(
    val gamesA: Int,
    val gamesB: Int,
    val tiebreakA: Int? = null,
    val tiebreakB: Int? = null,
    val isSuperTiebreak: Boolean = false
)

data class GameMomentumItem(
    val setNumber: Int,
    val gameNumber: Int,
    val winner: TeamSide,
    val server: TeamSide,
    val wasBreak: Boolean,
    val wasDecidingPoint: Boolean,
    val wasTiebreak: Boolean,
    val scoreAfter: String
)

data class TeamMatchStats(
    val totalPointsWon: Int = 0,
    val gamesWon: Int = 0,
    val servicePointsWon: Int = 0,
    val servicePointsPlayed: Int = 0,
    val returnPointsWon: Int = 0,
    val returnPointsPlayed: Int = 0,
    val serviceGamesHeld: Int = 0,
    val serviceGamesPlayed: Int = 0,
    val breakPointsWon: Int = 0,
    val breakPointsFaced: Int = 0,
    val aces: Int = 0,
    val doubleFaults: Int = 0,
    val winners: Int = 0,
    val unforcedErrors: Int = 0,
    val longestPointStreak: Int = 0,
    val maxLeadPoints: Int = 0
) {
    val serviceWinPct: Int
        get() = if (servicePointsPlayed == 0) 0 else (servicePointsWon * 100) / servicePointsPlayed

    val returnWinPct: Int
        get() = if (returnPointsPlayed == 0) 0 else (returnPointsWon * 100) / returnPointsPlayed

    val holdPct: Int
        get() = if (serviceGamesPlayed == 0) 0 else (serviceGamesHeld * 100) / serviceGamesPlayed
}

data class MatchStats(
    val teamA: TeamMatchStats = TeamMatchStats(),
    val teamB: TeamMatchStats = TeamMatchStats(),
    val totalPointsPlayed: Int = 0,
    val decidingPointsPlayed: Int = 0,
    val momentum: List<GameMomentumItem> = emptyList()
)

data class MatchSnapshot(
    val completedSets: List<CompletedSetScore> = emptyList(),
    val currentGamesA: Int = 0,
    val currentGamesB: Int = 0,
    val setsWonA: Int = 0,
    val setsWonB: Int = 0,
    val rawPointsA: Int = 0,
    val rawPointsB: Int = 0,
    val displayScoreA: String = "0",
    val displayScoreB: String = "0",
    val isInTiebreak: Boolean = false,
    val isSuperTiebreak: Boolean = false,
    val isPointsOnlyMode: Boolean = false,
    val tiebreakTarget: Int = 7,
    val tiebreakWinByTwo: Boolean = true,
    val servingTeam: TeamSide = TeamSide.TEAM_A,
    val servingPlayerIndex: Int = 0,
    val courtSide: CourtSide = CourtSide.DEUCE,
    val servesRemainingInTurn: Int = 1,
    val servesTotalInTurn: Int = 1,
    val deuceCount: Int = 0,
    val isDecidingPoint: Boolean = false,
    val decidingPointLabel: String? = null,
    val isBreakPointA: Boolean = false,
    val isBreakPointB: Boolean = false,
    val isSetPointA: Boolean = false,
    val isSetPointB: Boolean = false,
    val isMatchPointA: Boolean = false,
    val isMatchPointB: Boolean = false,
    val isLastGame: Boolean = false,
    val isLastPoint: Boolean = false,
    val isNextPointWins: Boolean = false,
    val isChangeEnds: Boolean = false,
    val progressPillText: String? = null,
    val statusLine: String? = null,
    val isMatchOver: Boolean = false,
    val isDraw: Boolean = false,
    val winnerTeam: TeamSide? = null,
    val finalScoreSummary: String = "0-0",
    val stats: MatchStats = MatchStats()
)
