package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.data.MatchRepository
import com.example.data.local.CourtPulseDatabase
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
        val repository = MatchRepository(db.matchDao())

        setContent {
            CourtPulseTheme {
                CourtPulseApp(repository = repository)
            }
        }
    }
}
