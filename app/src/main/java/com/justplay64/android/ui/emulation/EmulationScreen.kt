package com.justplay64.android.ui.emulation

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.justplay64.android.ui.viewmodel.EmulatorViewModel
import org.libsdl.app.SDLSurface

object N64Buttons {
    const val R_DPAD       = 0x0001
    const val L_DPAD       = 0x0002
    const val D_DPAD       = 0x0004
    const val U_DPAD       = 0x0008
    const val START_BUTTON = 0x0010
    const val Z_TRIG       = 0x0020
    const val B_BUTTON     = 0x0040
    const val A_BUTTON     = 0x0080
    const val R_CBUTTON    = 0x0100
    const val L_CBUTTON    = 0x0200
    const val D_CBUTTON    = 0x0400
    const val U_CBUTTON    = 0x0800
    const val R_TRIG       = 0x1000
    const val L_TRIG       = 0x2000
}

@Composable
fun EmulationScreen(
    viewModel: EmulatorViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    var buttonMask by remember { mutableIntStateOf(0) }
    var stickX by remember { mutableIntStateOf(0) }
    var stickY by remember { mutableIntStateOf(0) }

    fun updateControllerState(newMask: Int = buttonMask, newX: Int = stickX, newY: Int = stickY) {
        buttonMask = newMask
        stickX = newX
        stickY = newY
        viewModel.updateController(newMask, newX, newY)
    }

    DisposableEffect(Unit) {
        viewModel.startEmulation()
        onDispose {
            viewModel.stopEmulation()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Native SDL2 surface view for GLES rendering
        AndroidView(
            factory = { context ->
                SDLSurface(context)
            },
            modifier = Modifier.fillMaxSize()
        )

        // On-screen overlay controls
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        viewModel.stopEmulation()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Salir", fontSize = 12.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(onClick = { viewModel.saveState() }, modifier = Modifier.height(36.dp)) {
                        Text("Guardar", fontSize = 11.sp)
                    }
                    Button(onClick = { viewModel.loadState() }, modifier = Modifier.height(36.dp)) {
                        Text("Cargar", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val nextSlot = (state.saveSlot + 1) % 5
                            viewModel.setSaveSlot(nextSlot)
                        },
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("Slot ${state.saveSlot}", color = Color.White, fontSize = 11.sp)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1, 2, 4).forEach { s ->
                        OutlinedButton(
                            onClick = { viewModel.setSpeed(s) },
                            modifier = Modifier.height(36.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (state.speed == s) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else Color.Transparent
                            )
                        ) {
                            Text("${s}x", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Shoulder Triggers (L, Z, R)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Button(
                    onClick = {},
                    modifier = Modifier
                        .pointerInput(buttonMask) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val isDown = event.changes.any { it.pressed }
                                    val newMask = if (isDown) (buttonMask or N64Buttons.L_TRIG) else (buttonMask and N64Buttons.L_TRIG.inv())
                                    if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                }
                            }
                        },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                ) {
                    Text("L", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {},
                    modifier = Modifier
                        .pointerInput(buttonMask) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val isDown = event.changes.any { it.pressed }
                                    val newMask = if (isDown) (buttonMask or N64Buttons.Z_TRIG) else (buttonMask and N64Buttons.Z_TRIG.inv())
                                    if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                }
                            }
                        },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                ) {
                    Text("Z", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {},
                    modifier = Modifier
                        .pointerInput(buttonMask) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val isDown = event.changes.any { it.pressed }
                                    val newMask = if (isDown) (buttonMask or N64Buttons.R_TRIG) else (buttonMask and N64Buttons.R_TRIG.inv())
                                    if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                }
                            }
                        },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                ) {
                    Text("R", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            // Main Controls Layout
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left side: Analog Stick & D-Pad
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnalogJoystick(
                            onStickMove = { x, y ->
                                updateControllerState(newX = x, newY = y)
                            }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("STICK", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp)
                    }

                    // D-Pad
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .pointerInput(buttonMask) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val isDown = event.changes.any { it.pressed }
                                            val newMask = if (isDown) (buttonMask or N64Buttons.U_DPAD) else (buttonMask and N64Buttons.U_DPAD.inv())
                                            if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                        }
                                    }
                                },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                        ) {
                            Text("▲", color = Color.White, fontSize = 9.sp)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {},
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .pointerInput(buttonMask) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val isDown = event.changes.any { it.pressed }
                                                val newMask = if (isDown) (buttonMask or N64Buttons.L_DPAD) else (buttonMask and N64Buttons.L_DPAD.inv())
                                                if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                            }
                                        }
                                    },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                            ) {
                                Text("◀", color = Color.White, fontSize = 9.sp)
                            }

                            Button(
                                onClick = {},
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .pointerInput(buttonMask) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val isDown = event.changes.any { it.pressed }
                                                val newMask = if (isDown) (buttonMask or N64Buttons.R_DPAD) else (buttonMask and N64Buttons.R_DPAD.inv())
                                                if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                            }
                                        }
                                    },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                            ) {
                                Text("▶", color = Color.White, fontSize = 9.sp)
                            }
                        }

                        Button(
                            onClick = {},
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .pointerInput(buttonMask) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val isDown = event.changes.any { it.pressed }
                                            val newMask = if (isDown) (buttonMask or N64Buttons.D_DPAD) else (buttonMask and N64Buttons.D_DPAD.inv())
                                            if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                        }
                                    }
                                },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray)
                        ) {
                            Text("▼", color = Color.White, fontSize = 9.sp)
                        }
                    }
                }

                // Middle: Start Button
                Button(
                    onClick = {},
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .pointerInput(buttonMask) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val isDown = event.changes.any { it.pressed }
                                    val newMask = if (isDown) (buttonMask or N64Buttons.START_BUTTON) else (buttonMask and N64Buttons.START_BUTTON.inv())
                                    if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                }
                            }
                        },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                ) {
                    Text("START", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }

                // Right side: Action Buttons A/B + C-Buttons
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // A and B Buttons
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .pointerInput(buttonMask) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val isDown = event.changes.any { it.pressed }
                                            val newMask = if (isDown) (buttonMask or N64Buttons.B_BUTTON) else (buttonMask and N64Buttons.B_BUTTON.inv())
                                            if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                        }
                                    }
                                },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF009900))
                        ) {
                            Text("B", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }

                        Button(
                            onClick = {},
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .pointerInput(buttonMask) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val isDown = event.changes.any { it.pressed }
                                            val newMask = if (isDown) (buttonMask or N64Buttons.A_BUTTON) else (buttonMask and N64Buttons.A_BUTTON.inv())
                                            if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                        }
                                    }
                                },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0033CC))
                        ) {
                            Text("A", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        }
                    }

                    // C-Buttons (Yellow)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Button(
                            onClick = {},
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .pointerInput(buttonMask) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val isDown = event.changes.any { it.pressed }
                                            val newMask = if (isDown) (buttonMask or N64Buttons.U_CBUTTON) else (buttonMask and N64Buttons.U_CBUTTON.inv())
                                            if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                        }
                                    }
                                },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCC00))
                        ) {
                            Text("▲", color = Color.Black, fontSize = 9.sp)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {},
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .pointerInput(buttonMask) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val isDown = event.changes.any { it.pressed }
                                                val newMask = if (isDown) (buttonMask or N64Buttons.L_CBUTTON) else (buttonMask and N64Buttons.L_CBUTTON.inv())
                                                if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                            }
                                        }
                                    },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCC00))
                            ) {
                                Text("◀", color = Color.Black, fontSize = 9.sp)
                            }

                            Button(
                                onClick = {},
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .pointerInput(buttonMask) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val isDown = event.changes.any { it.pressed }
                                                val newMask = if (isDown) (buttonMask or N64Buttons.R_CBUTTON) else (buttonMask and N64Buttons.R_CBUTTON.inv())
                                                if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                            }
                                        }
                                    },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCC00))
                            ) {
                                Text("▶", color = Color.Black, fontSize = 9.sp)
                            }
                        }

                        Button(
                            onClick = {},
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .pointerInput(buttonMask) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val isDown = event.changes.any { it.pressed }
                                            val newMask = if (isDown) (buttonMask or N64Buttons.D_CBUTTON) else (buttonMask and N64Buttons.D_CBUTTON.inv())
                                            if (newMask != buttonMask) updateControllerState(newMask = newMask)
                                        }
                                    }
                                },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFCC00))
                        ) {
                            Text("▼", color = Color.Black, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalogJoystick(
    onStickMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val radius = 50f

    Box(
        modifier = modifier
            .size(110.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.2f))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        offsetX = 0f
                        offsetY = 0f
                        onStickMove(0, 0)
                    },
                    onDragCancel = {
                        offsetX = 0f
                        offsetY = 0f
                        onStickMove(0, 0)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(-radius, radius)
                        offsetY = (offsetY + dragAmount.y).coerceIn(-radius, radius)
                        val xAxis = ((offsetX / radius) * 80).toInt().coerceIn(-80, 80)
                        val yAxis = ((-offsetY / radius) * 80).toInt().coerceIn(-80, 80)
                        onStickMove(xAxis, yAxis)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.toInt(), offsetY.toInt()) }
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Red.copy(alpha = 0.8f))
        )
    }
}
