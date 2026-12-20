package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import com.example.model.MatchConfig
import com.example.model.MatchSnapshot
import com.example.model.TeamSide
import java.util.Locale

class VoiceAnnouncer(context: Context) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    @Volatile
    private var isReady: Boolean = false

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val langResult = tts?.setLanguage(Locale.US)
            isReady = langResult != TextToSpeech.LANG_MISSING_DATA &&
                langResult != TextToSpeech.LANG_NOT_SUPPORTED
            tts?.setSpeechRate(1.02f)
        }
    }

    fun speak(text: String) {
        if (!isReady || text.isBlank()) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cp_${System.currentTimeMillis()}")
    }

    fun announceScore(config: MatchConfig, snapshot: MatchSnapshot, lastWinner: TeamSide?) {
        if (!isReady) return
        val line = buildAnnouncement(config, snapshot, lastWinner)
        if (line.isNotBlank()) speak(line)
    }

    fun announceFault(isDoubleFault: Boolean) {
        if (!isReady) return
        speak(if (isDoubleFault) "Double fault" else "Fault, second serve")
    }

    private fun spokenPoint(raw: String): String = when (raw) {
        "0" -> "love"
        "15" -> "fifteen"
        "30" -> "thirty"
        "40" -> "forty"
        "AD" -> "advantage"
        "GP" -> "golden point"
        "★" -> "star point"
        else -> raw
    }

    private fun buildAnnouncement(config: MatchConfig, snapshot: MatchSnapshot, lastWinner: TeamSide?): String {
        val nameA = config.displayName(TeamSide.TEAM_A)
        val nameB = config.displayName(TeamSide.TEAM_B)

        if (snapshot.isMatchOver) {
            return if (snapshot.isDraw) {
                "Match finished in a draw, ${snapshot.finalScoreSummary}"
            } else {
                val winner = snapshot.winnerTeam?.let { config.displayName(it) } ?: "Winner"
                "Game, set, match, $winner"
            }
        }

        if (snapshot.isNextPointWins) {
            return "Sudden death. Next point wins"
        }

        if (snapshot.isDecidingPoint) {
            val label = if (snapshot.decidingPointLabel?.contains("STAR") == true) "Star point" else "Golden point"
            val tail = if (config.isMixedDoubles) "same gender receiver" else "receiver chooses side"
            return "$label, $tail"
        }

        if (snapshot.rawPointsA == 0 && snapshot.rawPointsB == 0 && !snapshot.isPointsOnlyMode && lastWinner != null) {
            val wName = config.displayName(lastWinner)
            val change = if (snapshot.isChangeEnds) ". Change ends" else ""
            return "Game $wName. ${snapshot.currentGamesA} to ${snapshot.currentGamesB}$change"
        }

        val server = snapshot.servingTeam
        val sScore = spokenPoint(if (server == TeamSide.TEAM_A) snapshot.displayScoreA else snapshot.displayScoreB)
        val rScore = spokenPoint(if (server == TeamSide.TEAM_A) snapshot.displayScoreB else snapshot.displayScoreA)

        val core = when {
            snapshot.displayScoreA == "AD" -> "Advantage $nameA"
            snapshot.displayScoreB == "AD" -> "Advantage $nameB"
            snapshot.displayScoreA == "40" && snapshot.displayScoreB == "40" -> "Deuce"
            sScore == rScore -> "$sScore all"
            else -> "$sScore, $rScore"
        }

        val suffix = when {
            snapshot.isMatchPointA || snapshot.isMatchPointB -> ". Match point"
            snapshot.isSetPointA || snapshot.isSetPointB -> ". Set point"
            snapshot.isBreakPointA || snapshot.isBreakPointB -> ". Break point"
            snapshot.isChangeEnds -> ". Change ends"
            else -> ""
        }

        return core + suffix
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
