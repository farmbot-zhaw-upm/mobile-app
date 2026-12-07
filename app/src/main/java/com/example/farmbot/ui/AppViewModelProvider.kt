package com.example.farmbot.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.farmbot.AppContainer
import com.example.farmbot.FarmBotApplication
import com.example.farmbot.ui.arm.ArmViewModel
import com.example.farmbot.ui.connect.ConnectionViewModel
import com.example.farmbot.ui.presets.PresetEditorViewModel
import com.example.farmbot.ui.presets.PresetsViewModel
import com.example.farmbot.ui.status.StatusViewModel
import com.example.farmbot.ui.vehicle.VehicleViewModel

// Tells viewModel() how to build each ViewModel with the pieces of the AppContainer:
// viewModel<ArmViewModel>(factory = AppViewModelProvider.Factory)
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            ConnectionViewModel(container().robotRepository, container().bluetooth)
        }
        initializer {
            ArmViewModel(container().robotRepository, container().presetRunner)
        }
        initializer {
            PresetsViewModel(container().robotRepository, container().presetRepository, container().presetRunner)
        }
        initializer {
            // The editor reads the id of the preset from the route (null for a new one)
            PresetEditorViewModel(createSavedStateHandle(), container().presetRepository)
        }
        initializer {
            VehicleViewModel(container().robotRepository, container().presetRunner)
        }
        initializer {
            StatusViewModel(container().robotRepository)
        }
    }
}

// The AppContainer of the running app
private fun CreationExtras.container(): AppContainer =
    (this[APPLICATION_KEY] as FarmBotApplication).container
