package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.EventRepository
import com.example.data.MatchRepository
import com.example.data.PlayerRepository
import com.example.data.local.CourtPulseDatabase
import com.example.data.local.PreferencesManager
import com.example.data.remote.SupabaseClient
import com.example.ui.CourtPulseApp
import com.example.ui.theme.CourtPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.parseColor("#070B10")),
            navigationBarStyle = SystemBarStyle.dark(Color.parseColor("#070B10"))
        )

        val db = CourtPulseDatabase.getInstance(applicationContext)
        val matchRepository = MatchRepository(db.matchDao())
        val playerRepository = PlayerRepository(db.playerDao())
        val eventRepository = EventRepository(db.eventDao(), matchRepository)
        val preferencesManager = PreferencesManager(applicationContext)
        val supabaseClient = SupabaseClient()

        setContent {
            CourtPulseTheme {
                CourtPulseApp(
                    repository = matchRepository,
                    playerRepository = playerRepository,
                    eventRepository = eventRepository,
                    preferencesManager = preferencesManager,
                    supabaseClient = supabaseClient
                )
            }
        }
    }
}
