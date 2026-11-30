package com.justplay64.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.justplay64.android.ui.emulation.EmulationScreen
import com.justplay64.android.ui.home.HomeScreen
import com.justplay64.android.ui.theme.JustPlay64Theme
import com.justplay64.android.ui.viewmodel.EmulatorViewModel
import org.libsdl.app.SDL

class MainActivity : ComponentActivity() {

    companion object {
        init {
            System.loadLibrary("justplay64")
        }
    }

    private val emulatorViewModel: EmulatorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SDL.setContext(this)
        SDL.setupJNI()
        SDL.initialize()

        setContent {
            JustPlay64Theme {
                var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }

                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (val screen = currentScreen) {
                            is Screen.Home -> {
                                HomeScreen(
                                    viewModel = emulatorViewModel,
                                    onRomLoaded = { title ->
                                        currentScreen = Screen.Emulation(title)
                                    }
                                )
                            }
                            is Screen.Emulation -> {
                                EmulationScreen(
                                    viewModel = emulatorViewModel,
                                    onBack = {
                                        currentScreen = Screen.Home
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

sealed interface Screen {
    object Home : Screen
    data class Emulation(val title: String) : Screen
}
