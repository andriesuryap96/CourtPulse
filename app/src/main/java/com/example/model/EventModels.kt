package com.example.model

import com.squareup.moshi.JsonClass

enum class Gender(val label: String, val shortCode: String) {
    MALE("Male", "M"),
    FEMALE("Female", "F"),
    UNSPECIFIED("Unspecified", "—")
}

enum class PartnerMode(val label: String, val shortLabel: String) {
    SINGLES("Singles (1v1)", "Singles"),
    FIXED_PARTNER("Fixed Partner (Pairs)", "Fixed Pairs"),
    FIXED_MIXED_PARTNER("Fixed Mixed (M + F)", "Mixed Pairs")
}

enum class EventType(val label: String, val shortLabel: String, val isSocialRotation: Boolean, val isIndividualRotation: Boolean) {
    AMERICANO_INDIVIDUAL("Americano (Individual)", "Americano", true, true),
    AMERICANO_TEAM("Team Americano (Pairs)", "Team Amer.", true, false),
    MEXICANO_INDIVIDUAL("Mexicano (Individual)", "Mexicano", true, true),
    MEXICANO_TEAM("Team Mexicano (Pairs)", "Team Mex.", true, false),
    ROUND_ROBIN("Round Robin", "Round Robin", false, false),
    GROUPS_TO_KNOCKOUT("Groups → Knockout", "Groups + KO", false, false),
    KNOCKOUT("Knockout Bracket", "Knockout", false, false)
}

enum class EventStage(val label: String) {
    ROUND("Round"),
    GROUP("Group Stage"),
    QF("Quarterfinal"),
    SF("Semifinal"),
    FINAL("Final"),
    THIRD_PLACE("3rd Place")
}

enum class EventStatus(val label: String) {
    SETUP("Setup"),
    ACTIVE("Active"),
    COMPLETED("Completed")
}

enum class FixtureStatus(val label: String) {
    PENDING("Upcoming"),
    LIVE("Live"),
    COMPLETED("Final")
}

data class StandingRow(
    val rank: Int,
    val participantId: Long,
    val label: String,
    val subLabel: String = "",
    val groupIndex: Int? = null,
    val played: Int = 0,
    val wins: Int = 0,
    val draws: Int = 0,
    val losses: Int = 0,
    val pointsFor: Int = 0,
    val pointsAgainst: Int = 0,
    val byes: Int = 0,
    val bonusComp: Int = 0,
    val tablePoints: Int = 0
) {
    val diff: Int get() = pointsFor - pointsAgainst
    val totalScore: Int get() = pointsFor + bonusComp
    val winRatePct: Int get() = if (played == 0) 0 else (wins * 100) / played
}

data class HeadToHeadSummary(
    val playerAName: String,
    val playerBName: String,
    val totalMatches: Int,
    val winsA: Int,
    val winsB: Int,
    val draws: Int,
    val pointsA: Int,
    val pointsB: Int,
    val asPartnersMatches: Int,
    val asPartnersWins: Int
)

@JsonClass(generateAdapter = true)
data class LiveCourtSummary(
    val label: String,
    val stage: String,
    val roundNumber: Int,
    val courtNumber: Int,
    val sideA: String,
    val sideB: String,
    val scoreA: String,
    val scoreB: String,
    val status: String,
    val winnerSide: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveStandingSummary(
    val rank: Int,
    val name: String,
    val groupName: String? = null,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val diff: Int,
    val score: Int
)

@JsonClass(generateAdapter = true)
data class LiveMatchDetail(
    val teamA: String,
    val teamB: String,
    val scoreA: String,
    val scoreB: String,
    val gamesA: Int = 0,
    val gamesB: Int = 0,
    val setsSummary: String = "0-0",
    val servingTeam: String = "TEAM_A",
    val serverName: String = "",
    val courtSide: String = "DEUCE",
    val statusBanner: String? = null,
    val progressText: String? = null,
    val isMatchOver: Boolean = false,
    val isDraw: Boolean = false,
    val winnerName: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveRoomSnapshot(
    val roomCode: String,
    val roomType: String, // "MATCH" or "EVENT"
    val title: String,
    val subtitle: String = "",
    val sport: String,
    val partnerMode: String = "",
    val status: String, // "LIVE" or "COMPLETED"
    val updatedAtMs: Long,
    val matchDetail: LiveMatchDetail? = null,
    val courts: List<LiveCourtSummary> = emptyList(),
    val standings: List<LiveStandingSummary> = emptyList(),
    val brackets: List<LiveCourtSummary> = emptyList()
)
