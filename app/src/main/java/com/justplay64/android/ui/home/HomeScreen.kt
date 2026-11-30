package com.justplay64.android.ui.home

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justplay64.android.ui.viewmodel.EmulatorViewModel

@Composable
fun HomeScreen(
    viewModel: EmulatorViewModel,
    onRomLoaded: (String) -> Unit
) {
    val state by viewModel.state.collectAsState()
    var isLoading by remember { mutableStateOf(false) }

    val romPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            isLoading = true
            viewModel.loadRomFromUri(it) { success, _ ->
                isLoading = false
                if (success) {
                    onRomLoaded(state.romTitle ?: state.selectedRomName ?: "game.z64")
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "🎮 JustPlay64",
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Nintendo 64 Emulator for Android",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(48.dp))

            Button(
                onClick = {
                    romPickerLauncher.launch(arrayOf("*/*"))
                },
                enabled = !isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = "Cargando ROM...", fontSize = 18.sp)
                } else {
                    Text(text = "Cargar ROM de N64", fontSize = 18.sp)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            state.selectedRomName?.let { name ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = "ROM seleccionada:", fontWeight = FontWeight.Bold)
                        Text(text = name)
                        state.romTitle?.let { title ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = "Título interno: $title", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = state.statusMessage.ifBlank { viewModel.stringFromJNI() },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}
