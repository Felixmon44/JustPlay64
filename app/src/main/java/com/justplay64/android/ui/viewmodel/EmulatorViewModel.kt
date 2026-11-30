package com.justplay64.android.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.justplay64.android.util.RomStorageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class EmulatorState(
    val selectedRomUri: Uri? = null,
    val selectedRomName: String? = null,
    val romTitle: String? = null,
    val isRomLoaded: Boolean = false,
    val isEmulating: Boolean = false,
    val statusMessage: String = "",
    val speed: Int = 1,
    val saveSlot: Int = 0
)

class EmulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(EmulatorState())
    val state: StateFlow<EmulatorState> = _state.asStateFlow()

    init {
        val configDir = File(application.filesDir, "config").apply { mkdirs() }.absolutePath
        val dataDir = File(application.filesDir, "data").apply { mkdirs() }.absolutePath

        val initSuccess = nativeInitCore(configDir, dataDir)
        val status = stringFromJNI()
        Log.i("EmulatorViewModel", "Core Init: $initSuccess | Status: $status")
        _state.update { it.copy(statusMessage = status) }
    }

    external fun stringFromJNI(): String
    external fun nativeInitCore(configDir: String, dataDir: String): Boolean
    external fun nativeLoadRom(path: String): Boolean
    external fun nativeGetRomTitle(): String
    external fun nativeStartEmulation(): Boolean
    external fun nativeStopEmulation(): Boolean
    external fun nativeSetControllerState(buttonMask: Int, xAxis: Int, yAxis: Int)
    external fun nativeSaveState(path: String): Boolean
    external fun nativeLoadState(path: String): Boolean
    external fun nativeSetSpeed(speedFactor: Int): Boolean

    fun updateController(buttonMask: Int, xAxis: Int, yAxis: Int) {
        nativeSetControllerState(buttonMask, xAxis, yAxis)
    }

    fun saveState(slot: Int = _state.value.saveSlot) {
        val saveDir = File(getApplication<Application>().filesDir, "saves").apply { mkdirs() }
        val romName = _state.value.romTitle?.replace(Regex("[^a-zA-Z0-9_-]"), "_") ?: "game"
        val file = File(saveDir, "${romName}_slot${slot}.st")
        val ok = nativeSaveState(file.absolutePath)
        Log.i("EmulatorViewModel", "Save state slot $slot: $ok at ${file.absolutePath}")
        _state.update {
            it.copy(statusMessage = if (ok) "Partida guardada en Slot $slot" else "Error al guardar estado")
        }
    }

    fun loadState(slot: Int = _state.value.saveSlot) {
        val saveDir = File(getApplication<Application>().filesDir, "saves")
        val romName = _state.value.romTitle?.replace(Regex("[^a-zA-Z0-9_-]"), "_") ?: "game"
        val file = File(saveDir, "${romName}_slot${slot}.st")
        if (file.exists()) {
            val ok = nativeLoadState(file.absolutePath)
            Log.i("EmulatorViewModel", "Load state slot $slot: $ok")
            _state.update {
                it.copy(statusMessage = if (ok) "Partida cargada desde Slot $slot" else "Error al cargar estado")
            }
        } else {
            _state.update { it.copy(statusMessage = "No existe guardado en Slot $slot") }
        }
    }

    fun loadRomFromUri(uri: Uri, onLoaded: (Boolean, String) -> Unit) {
        val context = getApplication<Application>()
        val displayName = RomStorageHelper.getDisplayName(context, uri)

        _state.update { it.copy(selectedRomUri = uri, selectedRomName = displayName) }

        viewModelScope.launch {
            val cachedFile = withContext(Dispatchers.IO) {
                RomStorageHelper.copyRomToCache(context, uri)
            }

            if (cachedFile == null || !cachedFile.exists()) {
                Log.e("EmulatorViewModel", "Failed to cache ROM file")
                onLoaded(false, "No se pudo leer el archivo ROM")
                return@launch
            }

            val success = withContext(Dispatchers.IO) {
                nativeLoadRom(cachedFile.absolutePath)
            }

            if (success) {
                val title = nativeGetRomTitle().ifBlank { displayName }
                _state.update {
                    it.copy(
                        isRomLoaded = true,
                        romTitle = title,
                        statusMessage = "ROM cargada: $title"
                    )
                }
                onLoaded(true, cachedFile.absolutePath)
            } else {
                _state.update {
                    it.copy(
                        isRomLoaded = false,
                        statusMessage = "Error al cargar la ROM en Mupen64Plus"
                    )
                }
                onLoaded(false, "Mupen64Plus rechazó la ROM")
            }
        }
    }

    fun startEmulation() {
        if (!_state.value.isRomLoaded) {
            Log.w("EmulatorViewModel", "Cannot start emulation without a loaded ROM")
            return
        }

        val success = nativeStartEmulation()
        if (success) {
            _state.update { it.copy(isEmulating = true) }
        }
    }

    fun stopEmulation() {
        nativeStopEmulation()
        _state.update { it.copy(isEmulating = false) }
    }

    fun setSpeed(speed: Int) {
        _state.update { it.copy(speed = speed) }
        nativeSetSpeed(speed)
    }

    fun setSaveSlot(slot: Int) {
        _state.update { it.copy(saveSlot = slot) }
    }

    override fun onCleared() {
        super.onCleared()
        stopEmulation()
    }
}
