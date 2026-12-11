package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.game.SkyHopperViewModel
import com.example.ui.game.SkyHopperRoute
import com.example.ui.theme.SkyHopperTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SkyHopperViewModel by viewModels {
        SkyHopperViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SkyHopperTheme {
                SkyHopperRoute(viewModel = viewModel)
            }
        }
    }
}
