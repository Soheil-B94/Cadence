package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.MetronomePreferencesRepository
import com.example.hardware.CameraTorchFlashController
import com.example.ui.MetronomeRoute
import com.example.ui.MetronomeViewModel
import com.example.ui.theme.CadenceTheme

class MainActivity : ComponentActivity() {

    private val preferencesRepository by lazy {
        MetronomePreferencesRepository(applicationContext)
    }

    private val cameraFlashController by lazy {
        CameraTorchFlashController(applicationContext)
    }

    private val metronomeViewModel: MetronomeViewModel by viewModels {
        MetronomeViewModel.Factory(
            preferences = preferencesRepository,
            flashOutput = cameraFlashController
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CadenceTheme {
                MetronomeRoute(viewModel = metronomeViewModel)
            }
        }
    }
}
